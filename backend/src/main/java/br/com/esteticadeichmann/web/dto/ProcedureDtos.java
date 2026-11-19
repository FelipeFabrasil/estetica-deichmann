package br.com.esteticadeichmann.web.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.UUID;

public final class ProcedureDtos {

    private ProcedureDtos() {}

    public record ProcedureRequest(
            @NotBlank String name,
            String category,
            @NotNull @Min(5) Integer durationMinutes,
            BigDecimal basePrice,
            Boolean active,
            String internalNotes) {}

    public record ProcedureResponse(
            UUID id,
            String name,
            String category,
            Integer durationMinutes,
            BigDecimal basePrice,
            boolean active,
            String internalNotes) {}
}
