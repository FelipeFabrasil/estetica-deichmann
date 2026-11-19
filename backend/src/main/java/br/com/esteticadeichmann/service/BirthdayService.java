package br.com.esteticadeichmann.service;

import br.com.esteticadeichmann.domain.BirthdaySend;
import br.com.esteticadeichmann.domain.Client;
import br.com.esteticadeichmann.domain.ReminderStatus;
import br.com.esteticadeichmann.repository.BirthdaySendRepository;
import br.com.esteticadeichmann.repository.ClientRepository;
import br.com.esteticadeichmann.web.ApiException;
import br.com.esteticadeichmann.web.dto.MessageDtos;
import br.com.esteticadeichmann.whatsapp.EvolutionWhatsAppClient;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BirthdayService {

    private static final Logger log = LoggerFactory.getLogger(BirthdayService.class);
    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");

    private final ClientRepository clientRepository;
    private final BirthdaySendRepository birthdaySendRepository;
    private final MessageTemplateService messageTemplateService;
    private final EvolutionWhatsAppClient whatsAppClient;

    public BirthdayService(
            ClientRepository clientRepository,
            BirthdaySendRepository birthdaySendRepository,
            MessageTemplateService messageTemplateService,
            EvolutionWhatsAppClient whatsAppClient) {
        this.clientRepository = clientRepository;
        this.birthdaySendRepository = birthdaySendRepository;
        this.messageTemplateService = messageTemplateService;
        this.whatsAppClient = whatsAppClient;
    }

    @Transactional(readOnly = true)
    public List<MessageDtos.BirthdaySendResponse> list(Integer year, String statusFilter) {
        int y = year == null ? LocalDate.now(ZONE).getYear() : year;
        ReminderStatus status = parseOptionalStatus(statusFilter);
        return birthdaySendRepository.findByYearAndOptionalStatus(y, status).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public int processTodaysBirthdays() {
        LocalDate today = LocalDate.now(ZONE);
        List<Client> birthdayClients =
                clientRepository.findByBirthdayMonthAndDay(today.getMonthValue(), today.getDayOfMonth());
        if (birthdayClients.isEmpty()) {
            return 0;
        }

        String template = messageTemplateService.resolveBirthdayBody();
        int processed = 0;
        for (Client client : birthdayClients) {
            if (birthdaySendRepository.existsByClientIdAndYear(client.getId(), today.getYear())) {
                BirthdaySend existing =
                        birthdaySendRepository.findByClientIdAndYear(client.getId(), today.getYear()).orElse(null);
                if (existing != null && existing.getStatus() == ReminderStatus.ENVIADO) {
                    continue;
                }
                if (existing != null && existing.getStatus() == ReminderStatus.PENDENTE) {
                    deliver(existing);
                    birthdaySendRepository.save(existing);
                    processed++;
                }
                continue;
            }

            BirthdaySend send = new BirthdaySend();
            send.setClient(client);
            send.setYear(today.getYear());
            send.setMessageBody(MessageTemplateService.personalize(template, client.getName(), null));
            send.setStatus(ReminderStatus.PENDENTE);
            deliver(send);
            birthdaySendRepository.save(send);
            processed++;
        }
        if (processed > 0) {
            log.info("Processados {} envios de aniversário WhatsApp", processed);
        }
        return processed;
    }

    @Transactional
    public MessageDtos.BirthdaySendResponse resend(UUID id) {
        BirthdaySend send = birthdaySendRepository
                .findDetailedById(id)
                .orElseThrow(() -> ApiException.notFound("Envio de aniversário não encontrado"));
        String template = messageTemplateService.resolveBirthdayBody();
        send.setMessageBody(MessageTemplateService.personalize(template, send.getClient().getName(), null));
        deliver(send);
        birthdaySendRepository.save(send);
        return toResponse(send);
    }

    private void deliver(BirthdaySend send) {
        EvolutionWhatsAppClient.SendResult result =
                whatsAppClient.sendText(send.getClient().getWhatsapp(), send.getMessageBody());
        if (result.success()) {
            send.setStatus(ReminderStatus.ENVIADO);
            send.setSentAt(Instant.now());
            send.setError(result.stubbed() ? "stub: Evolution API não configurada" : null);
        } else {
            send.setStatus(ReminderStatus.FALHOU);
            send.setError(result.error());
        }
    }

    private MessageDtos.BirthdaySendResponse toResponse(BirthdaySend send) {
        Client client = send.getClient();
        return new MessageDtos.BirthdaySendResponse(
                send.getId(),
                client.getId(),
                client.getName(),
                client.getWhatsapp(),
                send.getYear(),
                send.getStatus().name().toLowerCase(Locale.ROOT).replace('_', '-'),
                send.getMessageBody(),
                send.getError(),
                send.getSentAt() == null ? null : send.getSentAt().toString(),
                send.getCreatedAt() == null ? null : send.getCreatedAt().toString());
    }

    private ReminderStatus parseOptionalStatus(String statusFilter) {
        if (statusFilter == null || statusFilter.isBlank() || "todos".equalsIgnoreCase(statusFilter)) {
            return null;
        }
        String normalized = statusFilter.trim().toUpperCase(Locale.ROOT).replace('-', '_');
        if ("NA".equals(normalized) || "N/A".equals(normalized)) {
            return ReminderStatus.NA;
        }
        try {
            return ReminderStatus.valueOf(normalized);
        } catch (IllegalArgumentException ex) {
            throw ApiException.badRequest("Status inválido: " + statusFilter);
        }
    }
}
