package br.com.esteticadeichmann.service;

import br.com.esteticadeichmann.domain.Appointment;
import br.com.esteticadeichmann.domain.AppointmentStatus;
import br.com.esteticadeichmann.domain.Client;
import br.com.esteticadeichmann.domain.ReminderSettings;
import br.com.esteticadeichmann.domain.ReminderStatus;
import br.com.esteticadeichmann.repository.AppointmentRepository;
import br.com.esteticadeichmann.repository.ClientRepository;
import br.com.esteticadeichmann.repository.ReminderSettingsRepository;
import br.com.esteticadeichmann.web.ApiException;
import br.com.esteticadeichmann.web.dto.AppointmentDtos;
import br.com.esteticadeichmann.whatsapp.EvolutionWhatsAppClient;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReminderService {

    private static final Logger log = LoggerFactory.getLogger(ReminderService.class);
    private static final DateTimeFormatter MSG_FMT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm", Locale.forLanguageTag("pt-BR"));
    private static final List<AppointmentStatus> INACTIVE =
            List.of(AppointmentStatus.CANCELADO, AppointmentStatus.NO_SHOW);
    private static final List<ReminderStatus> RESCHEDULE_STATUSES =
            List.of(ReminderStatus.PENDENTE, ReminderStatus.FALHOU, ReminderStatus.NA);

    private final AppointmentRepository appointmentRepository;
    private final ReminderSettingsRepository reminderSettingsRepository;
    private final ClientRepository clientRepository;
    private final EvolutionWhatsAppClient whatsAppClient;
    private final Clock clock;

    public ReminderService(
            AppointmentRepository appointmentRepository,
            ReminderSettingsRepository reminderSettingsRepository,
            ClientRepository clientRepository,
            EvolutionWhatsAppClient whatsAppClient,
            Clock clock) {
        this.appointmentRepository = appointmentRepository;
        this.reminderSettingsRepository = reminderSettingsRepository;
        this.clientRepository = clientRepository;
        this.whatsAppClient = whatsAppClient;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public AppointmentDtos.ReminderSettingsResponse getSettings() {
        ReminderSettings settings = requireSettings();
        return toSettingsResponse(settings, null);
    }

    @Transactional
    public AppointmentDtos.ReminderSettingsResponse updateSettings(
            AppointmentDtos.ReminderSettingsUpdateRequest request) {
        int daysBefore = request.daysBefore();
        LocalTime sendTime = request.sendTime();
        if (sendTime == null) {
            throw ApiException.badRequest("Horário de envio é obrigatório");
        }
        // Normalize to minute precision (UI sends HH:mm)
        sendTime = sendTime.withSecond(0).withNano(0);

        ReminderSettings settings = requireSettings();
        settings.setDaysBefore(daysBefore);
        settings.setSendTime(sendTime);
        settings.setUpdatedAt(Instant.now());
        reminderSettingsRepository.save(settings);

        int rescheduled = rescheduleOpenReminders(settings);
        log.info(
                "Política de lembrete atualizada: {} dia(s) antes às {}; {} agendamento(s) recalculados",
                daysBefore,
                sendTime,
                rescheduled);
        return toSettingsResponse(settings, rescheduled);
    }

    public void scheduleReminder(Appointment appointment) {
        applySchedule(appointment, requireSettings());
    }

    public void rescheduleReminder(Appointment appointment) {
        ReminderSettings settings = requireSettings();
        LocalDateTime now = LocalDateTime.now(clock);
        if (appointment.isReminderManualSchedule()) {
            LocalDateTime manual = appointment.getReminderScheduledFor();
            if (manual != null
                    && manual.isBefore(appointment.getStartAt())
                    && appointment.getStartAt().isAfter(now)) {
                if (appointment.getReminderStatus() == ReminderStatus.ENVIADO) {
                    // Keep sent history unless the appointment moved enough to need another ping.
                    return;
                }
                appointment.setReminderStatus(ReminderStatus.PENDENTE);
                appointment.setReminderError(null);
                return;
            }
            // Manual slot no longer valid against the new appointment time — fall back to policy.
            appointment.setReminderManualSchedule(false);
        }
        if (appointment.getReminderStatus() == ReminderStatus.ENVIADO) {
            LocalDateTime scheduledFor = computeScheduledFor(appointment.getStartAt(), settings);
            // Already sent: only reopen if the new send window is still in the future.
            if (scheduledFor != null
                    && scheduledFor.isAfter(now)
                    && appointment.getStartAt().isAfter(now)) {
                appointment.setReminderStatus(ReminderStatus.PENDENTE);
                appointment.setReminderScheduledFor(scheduledFor);
                appointment.setReminderError(null);
                appointment.setReminderSentAt(null);
            }
            return;
        }
        applySchedule(appointment, settings);
    }

    public void cancelReminder(Appointment appointment) {
        if (appointment.getReminderStatus() == ReminderStatus.PENDENTE
                || appointment.getReminderStatus() == ReminderStatus.FALHOU) {
            appointment.setReminderStatus(ReminderStatus.CANCELADO);
            appointment.setReminderError(null);
        }
    }

    @Transactional(readOnly = true)
    public List<AppointmentDtos.ReminderResponse> list(String statusFilter, LocalDateTime from, LocalDateTime to) {
        ReminderStatus status = parseStatus(statusFilter);
        // Always bind concrete timestamps — see AppointmentRepository.findReminders.
        LocalDateTime fromDt = from != null ? from : LocalDateTime.of(1970, 1, 1, 0, 0);
        LocalDateTime toDt = to != null ? to : LocalDateTime.of(2099, 12, 31, 23, 59, 59);
        return appointmentRepository.findReminders(status, fromDt, toDt).stream()
                .map(this::toReminderResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public long countFailedFuture() {
        return appointmentRepository.countFailedFutureReminders(LocalDateTime.now(clock), INACTIVE);
    }

    @Transactional
    public void processDueReminders() {
        LocalDateTime now = LocalDateTime.now(clock);
        List<Appointment> due = appointmentRepository.findDueReminders(now, INACTIVE);
        for (Appointment appointment : due) {
            send(appointment);
            appointmentRepository.save(appointment);
        }
        if (!due.isEmpty()) {
            log.info("Processados {} lembretes WhatsApp", due.size());
        }
    }

    @Transactional
    public AppointmentDtos.ReminderResponse updateRecipient(
            UUID appointmentId, AppointmentDtos.ReminderRecipientUpdateRequest request) {
        Appointment appointment = requireActiveAppointment(appointmentId);
        Client recipient = clientRepository
                .findById(request.clientId())
                .orElseThrow(() -> ApiException.notFound("Cliente não encontrada"));
        applyRecipient(appointment, recipient);
        appointmentRepository.save(appointment);
        return toReminderResponse(appointment);
    }

    /**
     * Sets who receives the WhatsApp and the absolute day/time to send it.
     * Marks the schedule as manual so clinic-wide days-before policy won't overwrite it.
     */
    @Transactional
    public AppointmentDtos.ReminderResponse updateSchedule(
            UUID appointmentId, AppointmentDtos.ReminderScheduleUpdateRequest request) {
        Appointment appointment = requireActiveAppointment(appointmentId);
        LocalDateTime now = LocalDateTime.now(clock);
        if (!appointment.getStartAt().isAfter(now)) {
            throw ApiException.badRequest("Só é possível agendar envio antes do horário do agendamento");
        }
        LocalDateTime scheduledFor = request.scheduledFor().withSecond(0).withNano(0);
        if (!scheduledFor.isBefore(appointment.getStartAt())) {
            throw ApiException.badRequest("O envio precisa ser antes do horário do agendamento");
        }
        Client recipient = clientRepository
                .findById(request.clientId())
                .orElseThrow(() -> ApiException.notFound("Cliente não encontrada"));
        applyRecipient(appointment, recipient);
        appointment.setReminderScheduledFor(scheduledFor);
        appointment.setReminderStatus(ReminderStatus.PENDENTE);
        appointment.setReminderManualSchedule(true);
        appointment.setReminderError(null);
        appointment.setReminderSentAt(null);
        appointmentRepository.save(appointment);
        return toReminderResponse(appointment);
    }

    @Transactional(readOnly = true)
    public List<AppointmentDtos.ReminderResponse> listUpcomingForClient(UUID clientId) {
        clientRepository.findById(clientId).orElseThrow(() -> ApiException.notFound("Cliente não encontrada"));
        return appointmentRepository
                .findUpcomingByClient(clientId, LocalDateTime.now(clock), INACTIVE)
                .stream()
                .map(this::toReminderResponse)
                .toList();
    }

    @Transactional
    public AppointmentDtos.ReminderResponse resend(
            UUID appointmentId, AppointmentDtos.ReminderResendRequest request) {
        Appointment appointment = requireActiveAppointment(appointmentId);
        if (!appointment.getStartAt().isAfter(LocalDateTime.now(clock))) {
            throw ApiException.badRequest("Reenvio só é permitido antes do horário do agendamento");
        }
        if (request != null && request.clientId() != null) {
            Client recipient = clientRepository
                    .findById(request.clientId())
                    .orElseThrow(() -> ApiException.notFound("Cliente não encontrada"));
            applyRecipient(appointment, recipient);
        }
        send(appointment);
        appointmentRepository.save(appointment);
        return toReminderResponse(appointment);
    }

    private Appointment requireActiveAppointment(UUID appointmentId) {
        Appointment appointment = appointmentRepository
                .findById(appointmentId)
                .orElseThrow(() -> ApiException.notFound("Agendamento não encontrado"));
        if (INACTIVE.contains(appointment.getStatus())) {
            throw ApiException.badRequest("Agendamento cancelado/no-show — lembrete não se aplica");
        }
        return appointment;
    }

    private void applyRecipient(Appointment appointment, Client recipient) {
        if (recipient.getId().equals(appointment.getClient().getId())) {
            appointment.setReminderRecipient(null);
        } else {
            appointment.setReminderRecipient(recipient);
        }
    }

    private int rescheduleOpenReminders(ReminderSettings settings) {
        List<Appointment> open = appointmentRepository.findForReminderReschedule(
                LocalDateTime.now(clock), INACTIVE, RESCHEDULE_STATUSES);
        for (Appointment appointment : open) {
            applySchedule(appointment, settings);
            appointmentRepository.save(appointment);
        }
        return open.size();
    }

    private void applySchedule(Appointment appointment, ReminderSettings settings) {
        LocalDateTime scheduledFor = computeScheduledFor(appointment.getStartAt(), settings);
        LocalDateTime now = LocalDateTime.now(clock);
        // N/A only when there is no valid send slot, or the appointment already started.
        // If the configured send clock already passed but the session is still upcoming,
        // keep PENDENTE so the next cron tick sends ASAP (same-day late booking).
        if (scheduledFor == null || !appointment.getStartAt().isAfter(now)) {
            appointment.setReminderStatus(ReminderStatus.NA);
            appointment.setReminderScheduledFor(null);
            appointment.setReminderManualSchedule(false);
            appointment.setReminderError(null);
            return;
        }
        appointment.setReminderStatus(ReminderStatus.PENDENTE);
        appointment.setReminderScheduledFor(scheduledFor);
        appointment.setReminderManualSchedule(false);
        appointment.setReminderError(null);
        appointment.setReminderSentAt(null);
    }

    /**
     * Reminder fires at {@code sendTime} on {@code appointmentDate - daysBefore}.
     * Same day ({@code daysBefore}=0) is supported — e.g. 09:00 for a 16:00 appointment.
     * Returns null only when the send clock time is not strictly before the appointment start
     * (e.g. same-day 17:00 reminder for a 16:00 session).
     */
    static LocalDateTime computeScheduledFor(LocalDateTime appointmentStart, ReminderSettings settings) {
        LocalDate sendDate = appointmentStart.toLocalDate().minusDays(settings.getDaysBefore());
        LocalDateTime scheduledFor = LocalDateTime.of(sendDate, settings.getSendTime());
        // Same-day morning sends are valid whenever sendTime < appointment start.
        if (!scheduledFor.isBefore(appointmentStart)) {
            return null;
        }
        return scheduledFor;
    }

    private void send(Appointment appointment) {
        Client recipient = resolveRecipient(appointment);
        String whenPhrase = relativeDayPhrase(appointment.getStartAt());
        String message = "Olá " + recipient.getName()
                + "! Lembrete da Estética Deichmann: seu horário de "
                + appointment.getProcedure().getName()
                + " " + whenPhrase + ", " + appointment.getStartAt().format(MSG_FMT) + ".";
        EvolutionWhatsAppClient.SendResult result =
                whatsAppClient.sendText(recipient.getWhatsapp(), message);
        if (result.success()) {
            appointment.setReminderStatus(ReminderStatus.ENVIADO);
            appointment.setReminderSentAt(Instant.now());
            appointment.setReminderError(result.stubbed() ? "stub: Evolution API não configurada" : null);
        } else {
            appointment.setReminderStatus(ReminderStatus.FALHOU);
            appointment.setReminderError(result.error());
        }
    }

    static Client resolveRecipient(Appointment appointment) {
        Client override = appointment.getReminderRecipient();
        return override != null ? override : appointment.getClient();
    }

    private AppointmentDtos.ReminderResponse toReminderResponse(Appointment a) {
        Client recipient = resolveRecipient(a);
        return new AppointmentDtos.ReminderResponse(
                a.getId(),
                a.getClient().getId(),
                a.getClient().getName(),
                a.getProcedure().getName(),
                a.getStartAt(),
                a.getReminderScheduledFor(),
                reminderStatusLabel(a.getReminderStatus()),
                a.getReminderError(),
                a.getReminderSentAt() == null ? null : a.getReminderSentAt().toString(),
                recipient.getId(),
                recipient.getName(),
                recipient.getWhatsapp());
    }

    private String relativeDayPhrase(LocalDateTime appointmentStart) {
        long days = ChronoUnit.DAYS.between(LocalDate.now(clock), appointmentStart.toLocalDate());
        if (days <= 0) {
            return "é hoje";
        }
        if (days == 1) {
            return "é amanhã";
        }
        return "é em " + days + " dias";
    }

    private ReminderSettings requireSettings() {
        return reminderSettingsRepository
                .findSingleton()
                .orElseThrow(() -> ApiException.notFound("Configuração de lembretes não encontrada"));
    }

    private AppointmentDtos.ReminderSettingsResponse toSettingsResponse(
            ReminderSettings settings, Integer rescheduledCount) {
        return new AppointmentDtos.ReminderSettingsResponse(
                settings.getDaysBefore(),
                settings.getSendTime(),
                settings.getUpdatedAt() == null ? null : settings.getUpdatedAt().toString(),
                rescheduledCount);
    }

    private ReminderStatus parseStatus(String statusFilter) {
        if (statusFilter == null || statusFilter.isBlank()) {
            return ReminderStatus.PENDENTE;
        }
        String normalized = statusFilter.trim().toUpperCase(Locale.ROOT).replace('-', '_');
        if ("NA".equals(normalized) || "N/A".equals(normalized)) {
            return ReminderStatus.NA;
        }
        try {
            return ReminderStatus.valueOf(normalized);
        } catch (IllegalArgumentException ex) {
            throw ApiException.badRequest("Status de lembrete inválido: " + statusFilter);
        }
    }

    static String reminderStatusLabel(ReminderStatus status) {
        if (status == ReminderStatus.NA) {
            return "n/a";
        }
        return status.name().toLowerCase(Locale.ROOT).replace('_', '-');
    }
}
