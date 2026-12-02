package br.com.esteticadeichmann.web;

import br.com.esteticadeichmann.service.ReminderService;
import br.com.esteticadeichmann.web.dto.AppointmentDtos;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/reminders")
public class ReminderController {

    private final ReminderService reminderService;

    public ReminderController(ReminderService reminderService) {
        this.reminderService = reminderService;
    }

    @GetMapping
    public List<AppointmentDtos.ReminderResponse> list(
            @RequestParam(required = false, defaultValue = "pendente") String status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        LocalDateTime fromDt = from == null ? null : from.atStartOfDay();
        LocalDateTime toDt = to == null ? null : to.plusDays(1).atStartOfDay().minusNanos(1);
        return reminderService.list(status, fromDt, toDt);
    }

    @GetMapping("/settings")
    public AppointmentDtos.ReminderSettingsResponse getSettings() {
        return reminderService.getSettings();
    }

    @PutMapping("/settings")
    public AppointmentDtos.ReminderSettingsResponse updateSettings(
            @Valid @RequestBody AppointmentDtos.ReminderSettingsUpdateRequest request) {
        return reminderService.updateSettings(request);
    }

    @GetMapping("/failed-count")
    public Map<String, Long> failedCount() {
        return Map.of("count", reminderService.countFailedFuture());
    }

    @GetMapping("/upcoming")
    public List<AppointmentDtos.ReminderResponse> upcomingForClient(@RequestParam UUID clientId) {
        return reminderService.listUpcomingForClient(clientId);
    }

    @PutMapping("/{appointmentId}/recipient")
    public AppointmentDtos.ReminderResponse updateRecipient(
            @PathVariable UUID appointmentId,
            @Valid @RequestBody AppointmentDtos.ReminderRecipientUpdateRequest request) {
        return reminderService.updateRecipient(appointmentId, request);
    }

    @PutMapping("/{appointmentId}/schedule")
    public AppointmentDtos.ReminderResponse updateSchedule(
            @PathVariable UUID appointmentId,
            @Valid @RequestBody AppointmentDtos.ReminderScheduleUpdateRequest request) {
        return reminderService.updateSchedule(appointmentId, request);
    }

    @PostMapping("/{appointmentId}/resend")
    public AppointmentDtos.ReminderResponse resend(
            @PathVariable UUID appointmentId,
            @RequestBody(required = false) AppointmentDtos.ReminderResendRequest request) {
        return reminderService.resend(appointmentId, request);
    }
}
