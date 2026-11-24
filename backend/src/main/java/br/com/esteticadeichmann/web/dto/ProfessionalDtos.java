package br.com.esteticadeichmann.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

public final class ProfessionalDtos {

    private ProfessionalDtos() {}

    public record WorkHoursDto(
            int dayOfWeek,
            LocalTime startTime,
            LocalTime endTime,
            boolean active) {}

    public record TimeBlockDto(
            UUID id,
            LocalDateTime startAt,
            LocalDateTime endAt,
            String reason) {}

    public record ProfessionalResponse(
            UUID id,
            String name,
            boolean active,
            List<WorkHoursDto> workHours,
            List<TimeBlockDto> blocks) {}

    public record ProfessionalRequest(
            @NotBlank String name,
            Boolean active,
            @Valid List<WorkHoursDto> workHours) {}

    public record TimeBlockRequest(
            @NotNull LocalDateTime startAt,
            @NotNull LocalDateTime endAt,
            @NotBlank String reason) {}
}
