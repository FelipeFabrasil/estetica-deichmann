package br.com.esteticadeichmann.web.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public final class PackageDtos {

    private PackageDtos() {}

    public record PackageTemplateRequest(
            @NotBlank String name,
            @NotNull @Min(1) Integer sessionCount,
            UUID procedureId,
            String notes,
            Boolean active) {}

    public record PackageTemplateResponse(
            UUID id,
            String name,
            Integer sessionCount,
            UUID procedureId,
            String procedureName,
            String notes,
            boolean active) {}

    public record ClientPackageRequest(
            @NotNull UUID clientId,
            @NotNull UUID packageTemplateId,
            LocalDate startedAt,
            @Min(0) Integer sessionsUsed,
            String notes) {}

    public record ClientPackageUpdateRequest(
            @Min(0) Integer sessionsUsed,
            @Min(1) Integer sessionsTotal,
            String notes) {}

    public record ClientPackageResponse(
            UUID id,
            UUID clientId,
            String clientName,
            String clientWhatsapp,
            UUID packageTemplateId,
            String packageName,
            UUID procedureId,
            String procedureName,
            String status,
            LocalDate startedAt,
            LocalDateTime pausedAt,
            Integer sessionsTotal,
            Integer sessionsUsed,
            Integer daysPaused,
            String notes) {}

    public record FollowUpResponse(
            int thresholdDays,
            long count,
            List<ClientPackageResponse> items) {}

    public record RemindRequest(String message) {}

    public record RemindResponse(boolean success, boolean stubbed, String error, String messageBody) {}
}
