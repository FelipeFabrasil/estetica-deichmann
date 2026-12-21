package br.com.esteticadeichmann.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class ClientDtos {

    private ClientDtos() {}

    public record ClientRequest(
            @NotBlank String name,
            @NotBlank String whatsapp,
            String email,
            LocalDate birthDate,
            String notes) {}

    public record ClientResponse(
            UUID id,
            String name,
            String whatsapp,
            String email,
            LocalDate birthDate,
            String notes,
            String lastAppointmentLabel) {}

    public record ClientDetailResponse(
            UUID id,
            String name,
            String whatsapp,
            String email,
            LocalDate birthDate,
            String notes,
            List<HistoryItem> history,
            List<PackageDtos.ClientPackageResponse> packages) {}

    public record HistoryItem(
            UUID appointmentId,
            String startAt,
            String procedureName,
            String status,
            String treatmentNotes,
            String nextRecommendation) {}

    public record WhatsAppImportContactResponse(String name, String phone) {}

    public record WhatsAppImportPreviewResponse(List<WhatsAppImportContactResponse> contacts) {}

    public record ImportWhatsAppRequest(@NotEmpty List<@NotBlank String> phones) {}

    public record ImportWhatsAppResponse(
            int created,
            int matched,
            int skippedDuplicate,
            int skippedFelipe,
            int skippedInvalid,
            int fetched,
            String message) {}
}
