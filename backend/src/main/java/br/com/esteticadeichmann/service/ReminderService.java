package br.com.esteticadeichmann.service;

import br.com.esteticadeichmann.config.AppProperties;
import br.com.esteticadeichmann.domain.Appointment;
import br.com.esteticadeichmann.domain.AppointmentStatus;
import br.com.esteticadeichmann.domain.ReminderStatus;
import br.com.esteticadeichmann.repository.AppointmentRepository;
import br.com.esteticadeichmann.web.ApiException;
import br.com.esteticadeichmann.web.dto.AppointmentDtos;
import br.com.esteticadeichmann.whatsapp.EvolutionWhatsAppClient;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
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

    private final AppointmentRepository appointmentRepository;
    private final EvolutionWhatsAppClient whatsAppClient;
    private final AppProperties appProperties;

    public ReminderService(
            AppointmentRepository appointmentRepository,
            EvolutionWhatsAppClient whatsAppClient,
            AppProperties appProperties) {
        this.appointmentRepository = appointmentRepository;
        this.whatsAppClient = whatsAppClient;
        this.appProperties = appProperties;
    }

    public void scheduleReminder(Appointment appointment) {
        LocalDateTime scheduledFor =
                appointment.getStartAt().minusHours(appProperties.getReminder().getLookAheadHours());
        LocalDateTime now = LocalDateTime.now();
        if (scheduledFor.isBefore(now) || !appointment.getStartAt().isAfter(now)) {
            appointment.setReminderStatus(ReminderStatus.NA);
            appointment.setReminderScheduledFor(null);
            appointment.setReminderError(null);
            return;
        }
        appointment.setReminderStatus(ReminderStatus.PENDENTE);
        appointment.setReminderScheduledFor(scheduledFor);
        appointment.setReminderError(null);
        appointment.setReminderSentAt(null);
    }

    public void rescheduleReminder(Appointment appointment) {
        if (appointment.getReminderStatus() == ReminderStatus.ENVIADO) {
            // keep sent, but if start moved far enough, schedule a new one
            LocalDateTime scheduledFor =
                    appointment.getStartAt().minusHours(appProperties.getReminder().getLookAheadHours());
            if (scheduledFor.isAfter(LocalDateTime.now()) && appointment.getStartAt().isAfter(LocalDateTime.now())) {
                appointment.setReminderStatus(ReminderStatus.PENDENTE);
                appointment.setReminderScheduledFor(scheduledFor);
                appointment.setReminderError(null);
                appointment.setReminderSentAt(null);
            }
            return;
        }
        scheduleReminder(appointment);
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
        return appointmentRepository.findReminders(status, from, to).stream()
                .map(a -> new AppointmentDtos.ReminderResponse(
                        a.getId(),
                        a.getClient().getName(),
                        a.getProcedure().getName(),
                        a.getStartAt(),
                        a.getReminderScheduledFor(),
                        a.getReminderStatus().name().toLowerCase().replace('_', '-'),
                        a.getReminderError(),
                        a.getReminderSentAt() == null ? null : a.getReminderSentAt().toString()))
                .toList();
    }

    @Transactional(readOnly = true)
    public long countFailedFuture() {
        return appointmentRepository.countFailedFutureReminders(LocalDateTime.now(), INACTIVE);
    }

    @Transactional
    public void processDueReminders() {
        LocalDateTime now = LocalDateTime.now();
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
    public AppointmentDtos.ReminderResponse resend(UUID appointmentId) {
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> ApiException.notFound("Agendamento não encontrado"));
        if (INACTIVE.contains(appointment.getStatus())) {
            throw ApiException.badRequest("Agendamento cancelado/no-show — lembrete não se aplica");
        }
        if (!appointment.getStartAt().isAfter(LocalDateTime.now().plusHours(2))) {
            throw ApiException.badRequest("Reenvio só é permitido com mais de algumas horas de antecedência");
        }
        send(appointment);
        appointmentRepository.save(appointment);
        return new AppointmentDtos.ReminderResponse(
                appointment.getId(),
                appointment.getClient().getName(),
                appointment.getProcedure().getName(),
                appointment.getStartAt(),
                appointment.getReminderScheduledFor(),
                appointment.getReminderStatus().name().toLowerCase().replace('_', '-'),
                appointment.getReminderError(),
                appointment.getReminderSentAt() == null ? null : appointment.getReminderSentAt().toString());
    }

    private void send(Appointment appointment) {
        String message = "Olá " + appointment.getClient().getName()
                + "! Lembrete da Estética Deichmann: seu horário de "
                + appointment.getProcedure().getName()
                + " é amanhã, " + appointment.getStartAt().format(MSG_FMT) + ".";
        EvolutionWhatsAppClient.SendResult result =
                whatsAppClient.sendText(appointment.getClient().getWhatsapp(), message);
        if (result.success()) {
            appointment.setReminderStatus(ReminderStatus.ENVIADO);
            appointment.setReminderSentAt(Instant.now());
            appointment.setReminderError(result.stubbed() ? "stub: Evolution API não configurada" : null);
        } else {
            appointment.setReminderStatus(ReminderStatus.FALHOU);
            appointment.setReminderError(result.error());
        }
    }

    private ReminderStatus parseStatus(String statusFilter) {
        if (statusFilter == null || statusFilter.isBlank()) {
            return ReminderStatus.FALHOU;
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
}
