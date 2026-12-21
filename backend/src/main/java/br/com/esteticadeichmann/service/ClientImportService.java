package br.com.esteticadeichmann.service;

import br.com.esteticadeichmann.domain.Client;
import br.com.esteticadeichmann.repository.ClientRepository;
import br.com.esteticadeichmann.web.dto.ClientDtos;
import br.com.esteticadeichmann.whatsapp.EvolutionResponseParser.WhatsAppContact;
import br.com.esteticadeichmann.whatsapp.EvolutionWhatsAppClient;
import br.com.esteticadeichmann.whatsapp.WhatsAppPhones;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ClientImportService {

    private final ClientRepository clientRepository;
    private final EvolutionWhatsAppClient whatsAppClient;

    public ClientImportService(ClientRepository clientRepository, EvolutionWhatsAppClient whatsAppClient) {
        this.clientRepository = clientRepository;
        this.whatsAppClient = whatsAppClient;
    }

    /**
     * Pulls contacts from the configured Evolution instance and creates clinic clients for new phones.
     * Existing clients are matched by phone and left unchanged. Duplicates, groups, and Felipe's
     * number are skipped.
     */
    @Transactional
    public ClientDtos.ImportWhatsAppResponse importWhatsAppContacts() {
        List<WhatsAppContact> contacts = whatsAppClient.findContacts();
        Map<String, Client> byPhone = new HashMap<>();
        for (Client client : clientRepository.findAll()) {
            String canonical = WhatsAppPhones.canonical(client.getWhatsapp());
            if (canonical.isBlank()) {
                continue;
            }
            Client previous = byPhone.get(canonical);
            if (previous == null || (!previous.isActive() && client.isActive())) {
                byPhone.put(canonical, client);
            }
        }

        int created = 0;
        int matched = 0;
        int skippedDuplicate = 0;
        int skippedFelipe = 0;
        int skippedInvalid = 0;
        Set<String> seenInBatch = new HashSet<>();

        for (WhatsAppContact contact : contacts) {
            if (contact.group() || WhatsAppPhones.isNonPersonalJid(contact.jid())) {
                skippedInvalid++;
                continue;
            }
            String phone = WhatsAppPhones.phoneFromJid(contact.jid());
            if (!WhatsAppPhones.isImportablePhone(phone)) {
                skippedInvalid++;
                continue;
            }
            if (WhatsAppPhones.isFelipeNumber(phone) || WhatsAppPhones.isFelipeNumber(contact.jid())) {
                skippedFelipe++;
                continue;
            }
            if (!seenInBatch.add(phone)) {
                skippedDuplicate++;
                continue;
            }
            Client existing = byPhone.get(phone);
            if (existing != null && existing.isActive()) {
                matched++;
                continue;
            }
            if (existing != null) {
                existing.setActive(true);
                if (existing.getName() == null || existing.getName().isBlank()) {
                    existing.setName(displayName(contact.name(), phone));
                }
                clientRepository.save(existing);
                created++;
                continue;
            }

            Client client = new Client();
            client.setName(displayName(contact.name(), phone));
            client.setWhatsapp(phone);
            client.setActive(true);
            clientRepository.save(client);
            byPhone.put(phone, client);
            created++;
        }

        String message = "Importação concluída: "
                + created
                + " novo(s) ou reativado(s), "
                + matched
                + " já cadastrado(s), "
                + skippedDuplicate
                + " repetido(s) na agenda do WhatsApp, "
                + skippedFelipe
                + " ignorado(s) (número do Felipe), "
                + skippedInvalid
                + " sem telefone pessoal.";
        return new ClientDtos.ImportWhatsAppResponse(
                created, matched, skippedDuplicate, skippedFelipe, skippedInvalid, contacts.size(), message);
    }

    static String displayName(String rawName, String phone) {
        if (rawName != null && !rawName.isBlank()) {
            String trimmed = rawName.trim();
            if (trimmed.length() > 120) {
                return trimmed.substring(0, 120);
            }
            return trimmed;
        }
        return phone;
    }
}
