package br.com.esteticadeichmann.web.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

public final class AppointmentDtos {

    private AppointmentDtos() {}

    public record AppointmentRequest(
            @NotNull UUID clientId,
            @NotNull UUID procedureId,
            @NotNull LocalDateTime startAt,
            @NotNull @Min(5) Integer durationMinutes,
            String observations) {}

    public record CompleteRequest(String treatmentNotes, String nextRecommendation) {}

    public record CancelRequest(String reason) {}

    public record AppointmentResponse(
            UUID id,
            UUID clientId,
            String clientName,
            String clientWhatsapp,
            UUID procedureId,
            String procedureName,
            UUID professionalId,
            String professionalName,
            LocalDateTime startAt,
            LocalDateTime endAt,
            Integer durationMinutes,
            String status,
            String observations,
            String treatmentNotes,
            String nextRecommendation,
            String cancelReason,
            String reminderStatus,
            LocalDateTime reminderScheduledFor,
            String reminderSentAt,
            String reminderError) {}

    public record AgendaBlockItem(
            UUID id,
            LocalDateTime startAt,
            LocalDateTime endAt,
            String reason) {}

    public record AgendaResponse(
            ListItem[] appointments,
            AgendaBlockItem[] blocks,
            long failedRemindersCount) {

        public record ListItem(
                UUID id,
                LocalDateTime startAt,
                LocalDateTime endAt,
                String clientName,
                String procedureName,
                String status,
                String reminderStatus) {}
    }

    public record ReminderResponse(
            UUID appointmentId,
            UUID appointmentClientId,
            String clientName,
            String procedureName,
            LocalDateTime appointmentStartAt,
            LocalDateTime reminderScheduledFor,
            String reminderStatus,
            String reminderError,
            String reminderSentAt,
            UUID recipientClientId,
            String recipientClientName,
            String recipientWhatsapp) {}

    public record ReminderSettingsResponse(
            int daysBefore,
            LocalTime sendTime,
            String updatedAt,
            Integer rescheduledCount) {}

    public record ReminderSettingsUpdateRequest(
            @NotNull @Min(0) @Max(7) Integer daysBefore,
            @NotNull LocalTime sendTime) {}

    public record ReminderRecipientUpdateRequest(@NotNull UUID clientId) {}

    public record ReminderResendRequest(UUID clientId) {}

    /** Absolute WhatsApp send: who receives + day/time (not relative to appointment). */
    public record ReminderScheduleUpdateRequest(
            @NotNull UUID clientId, @NotNull LocalDateTime scheduledFor) {}
}
