package br.com.esteticadeichmann.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;

public final class MessageDtos {

    private MessageDtos() {}

    public static final String BIRTHDAY_TEMPLATE_CODE = "BIRTHDAY";

    public static final String DEFAULT_BIRTHDAY_BODY =
            "Olá {nome}! A Carol e a equipe da Estética Deichmann desejam um feliz aniversário! "
                    + "Que seu dia seja leve e especial. Com carinho, Estética Deichmann.";

    public record TemplateResponse(String code, String body, String updatedAt) {}

    public record TemplateUpdateRequest(@NotBlank String body) {}

    public record BirthdaySendResponse(
            UUID id,
            UUID clientId,
            String clientName,
            String clientWhatsapp,
            int year,
            String status,
            String messageBody,
            String error,
            String sentAt,
            String createdAt) {}

    public record CampaignCreateRequest(
            @NotBlank String title,
            @NotBlank String messageBody,
            UUID procedureId,
            @NotNull Boolean allClients,
            List<UUID> clientIds) {}

    public record CampaignSummaryResponse(
            UUID id,
            String title,
            String messageBody,
            UUID procedureId,
            String procedureName,
            int totalRecipients,
            int sentCount,
            int failedCount,
            int pendingCount,
            String createdAt) {}

    public record CampaignDetailResponse(
            UUID id,
            String title,
            String messageBody,
            UUID procedureId,
            String procedureName,
            String createdAt,
            List<CampaignRecipientResponse> recipients) {}

    public record CampaignRecipientResponse(
            UUID id,
            UUID clientId,
            String clientName,
            String clientWhatsapp,
            String status,
            String messageBody,
            String error,
            String sentAt) {}
}
