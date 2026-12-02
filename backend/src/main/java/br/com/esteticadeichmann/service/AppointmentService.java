package br.com.esteticadeichmann.service;

import br.com.esteticadeichmann.config.AppProperties;
import br.com.esteticadeichmann.domain.*;
import br.com.esteticadeichmann.repository.AppointmentRepository;
import br.com.esteticadeichmann.repository.ClientRepository;
import br.com.esteticadeichmann.repository.ProcedureRepository;
import br.com.esteticadeichmann.repository.TimeBlockRepository;
import br.com.esteticadeichmann.web.ApiException;
import br.com.esteticadeichmann.web.dto.AppointmentDtos;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AppointmentService {

    private static final List<AppointmentStatus> INACTIVE = List.of(
            AppointmentStatus.CANCELADO, AppointmentStatus.NO_SHOW);
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    private final AppointmentRepository appointmentRepository;
    private final ClientRepository clientRepository;
    private final ProcedureRepository procedureRepository;
    private final TimeBlockRepository timeBlockRepository;
    private final ProfessionalService professionalService;
    private final AppProperties appProperties;
    private final ReminderService reminderService;

    public AppointmentService(
            AppointmentRepository appointmentRepository,
            ClientRepository clientRepository,
            ProcedureRepository procedureRepository,
            TimeBlockRepository timeBlockRepository,
            ProfessionalService professionalService,
            AppProperties appProperties,
            ReminderService reminderService) {
        this.appointmentRepository = appointmentRepository;
        this.clientRepository = clientRepository;
        this.procedureRepository = procedureRepository;
        this.timeBlockRepository = timeBlockRepository;
        this.professionalService = professionalService;
        this.appProperties = appProperties;
        this.reminderService = reminderService;
    }

    @Transactional(readOnly = true)
    public AppointmentDtos.AgendaResponse agenda(LocalDate from, LocalDate to) {
        Professional professional = professionalService.requireProfessional();
        LocalDateTime rangeStart = from.atStartOfDay();
        LocalDateTime rangeEnd = to.plusDays(1).atStartOfDay();

        var appointments = appointmentRepository
                .findInRange(professional.getId(), rangeStart, rangeEnd, INACTIVE)
                .stream()
                .map(a -> new AppointmentDtos.AgendaResponse.ListItem(
                        a.getId(),
                        a.getStartAt(),
                        a.getEndAt(),
                        a.getClient().getName(),
                        a.getProcedure().getName(),
                        statusLabel(a.getStatus()),
                        statusLabel(a.getReminderStatus())))
                .toArray(AppointmentDtos.AgendaResponse.ListItem[]::new);

        var blocks = timeBlockRepository.findInRange(professional.getId(), rangeStart, rangeEnd).stream()
                .map(b -> new AppointmentDtos.AgendaBlockItem(b.getId(), b.getStartAt(), b.getEndAt(), b.getReason()))
                .toArray(AppointmentDtos.AgendaBlockItem[]::new);

        long failed = appointmentRepository.countFailedFutureReminders(LocalDateTime.now(), INACTIVE);
        return new AppointmentDtos.AgendaResponse(appointments, blocks, failed);
    }

    @Transactional(readOnly = true)
    public AppointmentDtos.AppointmentResponse get(UUID id) {
        return toResponse(find(id));
    }

    @Transactional
    public AppointmentDtos.AppointmentResponse create(AppointmentDtos.AppointmentRequest request) {
        Professional professional = professionalService.requireProfessional();
        Client client = clientRepository.findById(request.clientId())
                .orElseThrow(() -> ApiException.notFound("Cliente não encontrado"));
        if (!client.isActive()) {
            throw ApiException.badRequest("Cliente excluído");
        }
        Procedure procedure = procedureRepository.findById(request.procedureId())
                .orElseThrow(() -> ApiException.notFound("Procedimento não encontrado"));
        if (!procedure.isActive()) {
            throw ApiException.badRequest("Procedimento inativo");
        }

        LocalDateTime startAt = request.startAt();
        LocalDateTime endAt = startAt.plusMinutes(request.durationMinutes());
        validateSlot(professional, startAt, endAt, null);

        Appointment appointment = new Appointment();
        appointment.setClient(client);
        appointment.setProcedure(procedure);
        appointment.setProfessional(professional);
        appointment.setStartAt(startAt);
        appointment.setEndAt(endAt);
        appointment.setDurationMinutes(request.durationMinutes());
        appointment.setObservations(blankToNull(request.observations()));
        appointment.setStatus(AppointmentStatus.AGENDADO);
        reminderService.scheduleReminder(appointment);

        return toResponse(appointmentRepository.save(appointment));
    }

    @Transactional
    public AppointmentDtos.AppointmentResponse update(UUID id, AppointmentDtos.AppointmentRequest request) {
        Appointment appointment = find(id);
        if (appointment.getStatus() == AppointmentStatus.CONCLUIDO
                || appointment.getStatus() == AppointmentStatus.CANCELADO
                || appointment.getStatus() == AppointmentStatus.NO_SHOW) {
            throw ApiException.badRequest("Não é possível remarcar este agendamento");
        }

        Client client = clientRepository.findById(request.clientId())
                .orElseThrow(() -> ApiException.notFound("Cliente não encontrado"));
        if (!client.isActive()) {
            throw ApiException.badRequest("Cliente excluído");
        }
        Procedure procedure = procedureRepository.findById(request.procedureId())
                .orElseThrow(() -> ApiException.notFound("Procedimento não encontrado"));

        LocalDateTime startAt = request.startAt();
        LocalDateTime endAt = startAt.plusMinutes(request.durationMinutes());
        validateSlot(appointment.getProfessional(), startAt, endAt, appointment.getId());

        appointment.setClient(client);
        appointment.setProcedure(procedure);
        appointment.setStartAt(startAt);
        appointment.setEndAt(endAt);
        appointment.setDurationMinutes(request.durationMinutes());
        appointment.setObservations(blankToNull(request.observations()));
        reminderService.rescheduleReminder(appointment);

        return toResponse(appointmentRepository.save(appointment));
    }

    @Transactional
    public AppointmentDtos.AppointmentResponse confirm(UUID id) {
        Appointment appointment = find(id);
        if (appointment.getStatus() != AppointmentStatus.AGENDADO) {
            throw ApiException.badRequest("Somente agendamentos com status agendado podem ser confirmados");
        }
        appointment.setStatus(AppointmentStatus.CONFIRMADO);
        return toResponse(appointmentRepository.save(appointment));
    }

    @Transactional
    public AppointmentDtos.AppointmentResponse complete(UUID id, AppointmentDtos.CompleteRequest request) {
        Appointment appointment = find(id);
        if (appointment.getStatus() != AppointmentStatus.AGENDADO
                && appointment.getStatus() != AppointmentStatus.CONFIRMADO) {
            throw ApiException.badRequest("Não é possível concluir este agendamento");
        }
        appointment.setTreatmentNotes(blankToNull(request.treatmentNotes()));
        appointment.setNextRecommendation(blankToNull(request.nextRecommendation()));
        appointment.setStatus(AppointmentStatus.CONCLUIDO);
        if (appointment.getReminderStatus() == ReminderStatus.PENDENTE) {
            appointment.setReminderStatus(ReminderStatus.CANCELADO);
        }
        return toResponse(appointmentRepository.save(appointment));
    }

    @Transactional
    public AppointmentDtos.AppointmentResponse cancel(UUID id, AppointmentDtos.CancelRequest request) {
        Appointment appointment = find(id);
        if (appointment.getStatus() == AppointmentStatus.CONCLUIDO) {
            throw ApiException.badRequest("Atendimento já concluído");
        }
        appointment.setStatus(AppointmentStatus.CANCELADO);
        appointment.setCancelReason(request == null ? null : blankToNull(request.reason()));
        reminderService.cancelReminder(appointment);
        return toResponse(appointmentRepository.save(appointment));
    }

    /** Cancels future booked appointments for a client (used when soft-deleting the client). */
    @Transactional
    public int cancelUpcomingForClient(UUID clientId, String reason) {
        List<Appointment> upcoming =
                appointmentRepository.findUpcomingByClient(clientId, LocalDateTime.now(), INACTIVE);
        int cancelled = 0;
        for (Appointment appointment : upcoming) {
            if (appointment.getStatus() != AppointmentStatus.AGENDADO
                    && appointment.getStatus() != AppointmentStatus.CONFIRMADO) {
                continue;
            }
            appointment.setStatus(AppointmentStatus.CANCELADO);
            appointment.setCancelReason(blankToNull(reason));
            reminderService.cancelReminder(appointment);
            appointmentRepository.save(appointment);
            cancelled++;
        }
        return cancelled;
    }

    @Transactional
    public AppointmentDtos.AppointmentResponse noShow(UUID id) {
        Appointment appointment = find(id);
        if (appointment.getStatus() != AppointmentStatus.AGENDADO
                && appointment.getStatus() != AppointmentStatus.CONFIRMADO) {
            throw ApiException.badRequest("Status inválido para no-show");
        }
        appointment.setStatus(AppointmentStatus.NO_SHOW);
        reminderService.cancelReminder(appointment);
        return toResponse(appointmentRepository.save(appointment));
    }

    private void validateSlot(Professional professional, LocalDateTime startAt, LocalDateTime endAt, UUID excludeId) {
        if (!endAt.isAfter(startAt)) {
            throw ApiException.badRequest("Horário de término inválido");
        }

        int day = startAt.getDayOfWeek().getValue();
        WorkHours hours = professional.getWorkHours().stream()
                .filter(h -> h.getDayOfWeek() == day && h.isActive())
                .findFirst()
                .orElse(null);
        if (hours == null) {
            throw ApiException.conflict("Profissional não atende neste dia da semana");
        }
        LocalTime startTime = startAt.toLocalTime();
        LocalTime endTime = endAt.toLocalTime();
        if (endAt.toLocalDate().isAfter(startAt.toLocalDate())
                || startTime.isBefore(hours.getStartTime())
                || endTime.isAfter(hours.getEndTime())) {
            throw ApiException.conflict("Horário fora da jornada de trabalho ("
                    + hours.getStartTime().format(TIME_FMT) + "–" + hours.getEndTime().format(TIME_FMT) + ")");
        }

        if (timeBlockRepository.hasOverlap(professional.getId(), startAt, endAt)) {
            throw ApiException.conflict("Horário conflita com bloqueio (folga/almoço)");
        }

        if (appointmentRepository.hasConflict(professional.getId(), startAt, endAt, excludeId, INACTIVE)) {
            List<Appointment> overlaps = appointmentRepository.findInRange(
                    professional.getId(), startAt, endAt, INACTIVE);
            String detail = overlaps.stream()
                    .filter(a -> excludeId == null || !a.getId().equals(excludeId))
                    .filter(a -> a.getStartAt().isBefore(endAt) && a.getEndAt().isAfter(startAt))
                    .findFirst()
                    .map(a -> "Já existe atendimento das "
                            + a.getStartAt().format(TIME_FMT) + "–" + a.getEndAt().format(TIME_FMT))
                    .orElse("Já existe atendimento neste horário");
            throw ApiException.conflict(detail);
        }
    }

    private Appointment find(UUID id) {
        return appointmentRepository.findDetailedById(id)
                .orElseThrow(() -> ApiException.notFound("Agendamento não encontrado"));
    }

    AppointmentDtos.AppointmentResponse toResponse(Appointment a) {
        // ensure associations loaded
        a.getClient().getName();
        a.getProcedure().getName();
        a.getProfessional().getName();
        Instant sent = a.getReminderSentAt();
        return new AppointmentDtos.AppointmentResponse(
                a.getId(),
                a.getClient().getId(),
                a.getClient().getName(),
                a.getClient().getWhatsapp(),
                a.getProcedure().getId(),
                a.getProcedure().getName(),
                a.getProfessional().getId(),
                a.getProfessional().getName(),
                a.getStartAt(),
                a.getEndAt(),
                a.getDurationMinutes(),
                statusLabel(a.getStatus()),
                a.getObservations(),
                a.getTreatmentNotes(),
                a.getNextRecommendation(),
                a.getCancelReason(),
                statusLabel(a.getReminderStatus()),
                a.getReminderScheduledFor(),
                sent == null ? null : sent.toString(),
                a.getReminderError());
    }

    private String statusLabel(Enum<?> status) {
        if (status == ReminderStatus.NA) {
            return "n/a";
        }
        if (status == AppointmentStatus.NO_SHOW) {
            return "no-show";
        }
        return status.name().toLowerCase().replace('_', '-');
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
