package br.com.esteticadeichmann.service;

import br.com.esteticadeichmann.domain.Campaign;
import br.com.esteticadeichmann.domain.CampaignRecipient;
import br.com.esteticadeichmann.domain.Client;
import br.com.esteticadeichmann.domain.Procedure;
import br.com.esteticadeichmann.domain.ReminderStatus;
import br.com.esteticadeichmann.repository.CampaignRepository;
import br.com.esteticadeichmann.repository.ClientRepository;
import br.com.esteticadeichmann.repository.ProcedureRepository;
import br.com.esteticadeichmann.web.ApiException;
import br.com.esteticadeichmann.web.dto.MessageDtos;
import br.com.esteticadeichmann.whatsapp.EvolutionWhatsAppClient;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CampaignService {

    private static final Logger log = LoggerFactory.getLogger(CampaignService.class);

    private final CampaignRepository campaignRepository;
    private final ClientRepository clientRepository;
    private final ProcedureRepository procedureRepository;
    private final EvolutionWhatsAppClient whatsAppClient;

    public CampaignService(
            CampaignRepository campaignRepository,
            ClientRepository clientRepository,
            ProcedureRepository procedureRepository,
            EvolutionWhatsAppClient whatsAppClient) {
        this.campaignRepository = campaignRepository;
        this.clientRepository = clientRepository;
        this.procedureRepository = procedureRepository;
        this.whatsAppClient = whatsAppClient;
    }

    @Transactional(readOnly = true)
    public List<MessageDtos.CampaignSummaryResponse> list() {
        return campaignRepository.findAllDetailed().stream().map(this::toSummary).toList();
    }

    @Transactional(readOnly = true)
    public MessageDtos.CampaignDetailResponse get(UUID id) {
        Campaign campaign = campaignRepository
                .findDetailedById(id)
                .orElseThrow(() -> ApiException.notFound("Campanha não encontrada"));
        return toDetail(campaign);
    }

    @Transactional
    public MessageDtos.CampaignDetailResponse createAndSend(MessageDtos.CampaignCreateRequest request) {
        String title = request.title().trim();
        String messageBody = request.messageBody().trim();
        if (title.isBlank()) {
            throw ApiException.badRequest("Título obrigatório");
        }
        if (messageBody.isBlank()) {
            throw ApiException.badRequest("Mensagem obrigatória");
        }
        if (messageBody.length() > 4000) {
            throw ApiException.badRequest("Mensagem muito longa (máx. 4000)");
        }

        List<Client> recipients = resolveRecipients(request);
        if (recipients.isEmpty()) {
            throw ApiException.badRequest("Selecione ao menos uma cliente");
        }

        Procedure procedure = null;
        if (request.procedureId() != null) {
            procedure = procedureRepository
                    .findById(request.procedureId())
                    .orElseThrow(() -> ApiException.notFound("Procedimento não encontrado"));
        }

        Campaign campaign = new Campaign();
        campaign.setTitle(title);
        campaign.setMessageBody(messageBody);
        campaign.setProcedure(procedure);

        String procedureName = procedure == null ? null : procedure.getName();
        for (Client client : recipients) {
            CampaignRecipient recipient = new CampaignRecipient();
            recipient.setCampaign(campaign);
            recipient.setClient(client);
            recipient.setMessageBody(
                    MessageTemplateService.personalize(messageBody, client.getName(), procedureName));
            recipient.setStatus(ReminderStatus.PENDENTE);
            campaign.getRecipients().add(recipient);
        }

        Campaign saved = campaignRepository.save(campaign);

        int sent = 0;
        int failed = 0;
        for (CampaignRecipient recipient : saved.getRecipients()) {
            deliver(recipient);
            if (recipient.getStatus() == ReminderStatus.ENVIADO) {
                sent++;
            } else {
                failed++;
            }
        }
        campaignRepository.save(saved);
        log.info("Campanha '{}' enviada: {} ok, {} falhas", title, sent, failed);

        return campaignRepository
                .findDetailedById(saved.getId())
                .map(this::toDetail)
                .orElseGet(() -> toDetail(saved));
    }

    private List<Client> resolveRecipients(MessageDtos.CampaignCreateRequest request) {
        if (Boolean.TRUE.equals(request.allClients())) {
            return clientRepository.findByActiveTrueOrderByNameAsc();
        }
        List<UUID> ids = request.clientIds() == null ? List.of() : request.clientIds();
        if (ids.isEmpty()) {
            return List.of();
        }
        Set<UUID> unique = new LinkedHashSet<>(ids);
        List<Client> found = clientRepository.findAllById(unique);
        if (found.size() != unique.size()) {
            throw ApiException.badRequest("Uma ou mais clientes não foram encontradas");
        }
        List<Client> ordered = new ArrayList<>(found);
        ordered.sort((a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        return ordered;
    }

    private void deliver(CampaignRecipient recipient) {
        EvolutionWhatsAppClient.SendResult result =
                whatsAppClient.sendText(recipient.getClient().getWhatsapp(), recipient.getMessageBody());
        if (result.success()) {
            recipient.setStatus(ReminderStatus.ENVIADO);
            recipient.setSentAt(Instant.now());
            recipient.setError(result.stubbed() ? "stub: Evolution API não configurada" : null);
        } else {
            recipient.setStatus(ReminderStatus.FALHOU);
            recipient.setError(result.error());
        }
    }

    private MessageDtos.CampaignSummaryResponse toSummary(Campaign campaign) {
        int sent = 0;
        int failed = 0;
        int pending = 0;
        // recipients may not be loaded on list query — count via size if loaded, else 0 bags
        List<CampaignRecipient> recipients = campaign.getRecipients();
        int total = recipients == null ? 0 : recipients.size();
        if (recipients != null) {
            for (CampaignRecipient r : recipients) {
                if (r.getStatus() == ReminderStatus.ENVIADO) {
                    sent++;
                } else if (r.getStatus() == ReminderStatus.FALHOU) {
                    failed++;
                } else {
                    pending++;
                }
            }
        }
        Procedure procedure = campaign.getProcedure();
        return new MessageDtos.CampaignSummaryResponse(
                campaign.getId(),
                campaign.getTitle(),
                campaign.getMessageBody(),
                procedure == null ? null : procedure.getId(),
                procedure == null ? null : procedure.getName(),
                total,
                sent,
                failed,
                pending,
                campaign.getCreatedAt() == null ? null : campaign.getCreatedAt().toString());
    }

    private MessageDtos.CampaignDetailResponse toDetail(Campaign campaign) {
        Procedure procedure = campaign.getProcedure();
        List<MessageDtos.CampaignRecipientResponse> recipients = campaign.getRecipients().stream()
                .map(r -> new MessageDtos.CampaignRecipientResponse(
                        r.getId(),
                        r.getClient().getId(),
                        r.getClient().getName(),
                        r.getClient().getWhatsapp(),
                        r.getStatus().name().toLowerCase(Locale.ROOT).replace('_', '-'),
                        r.getMessageBody(),
                        r.getError(),
                        r.getSentAt() == null ? null : r.getSentAt().toString()))
                .toList();
        return new MessageDtos.CampaignDetailResponse(
                campaign.getId(),
                campaign.getTitle(),
                campaign.getMessageBody(),
                procedure == null ? null : procedure.getId(),
                procedure == null ? null : procedure.getName(),
                campaign.getCreatedAt() == null ? null : campaign.getCreatedAt().toString(),
                recipients);
    }
}
