package br.com.esteticadeichmann.service;

import br.com.esteticadeichmann.domain.Client;
import br.com.esteticadeichmann.repository.ClientRepository;
import br.com.esteticadeichmann.web.ApiException;
import br.com.esteticadeichmann.web.dto.ClientDtos;
import br.com.esteticadeichmann.whatsapp.EvolutionResponseParser.WhatsAppContact;
import br.com.esteticadeichmann.whatsapp.EvolutionWhatsAppClient;
import br.com.esteticadeichmann.whatsapp.WhatsAppPhones;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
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
     * Lists personal contacts from the open session of {@code EVOLUTION_INSTANCE} only.
     * Groups, contacts without a personal phone, already registered active phones, duplicates,
     * and Felipe's number are omitted. Refuses when that instance is not open or has no owner.
     */
    @Transactional(readOnly = true)
    public ClientDtos.WhatsAppImportPreviewResponse previewWhatsAppContacts() {
        List<WhatsAppContact> contacts = whatsAppClient.findContacts();
        Map<String, Client> byPhone = clientsByCanonicalPhone();
        Map<String, Candidate> importable = importableCandidates(contacts, byPhone);
        List<ClientDtos.WhatsAppImportContactResponse> items = importable.values().stream()
                .sorted(Comparator.comparing(Candidate::name, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(Candidate::phone))
                .map(candidate -> new ClientDtos.WhatsAppImportContactResponse(candidate.name(), candidate.phone()))
                .toList();
        return new ClientDtos.WhatsAppImportPreviewResponse(items);
    }

    /**
     * Imports only the selected phones from the open session of {@code EVOLUTION_INSTANCE}.
     * Existing clients are matched by phone and left unchanged. Groups, contacts without a personal
     * phone, duplicates, and Felipe's number are skipped even if they appear in the request.
     * Refuses when that instance is not open or has no owner number.
     */
    @Transactional
    public ClientDtos.ImportWhatsAppResponse importWhatsAppContacts(List<String> selectedPhones) {
        Set<String> selected = canonicalSelection(selectedPhones);
        if (selected.isEmpty()) {
            throw ApiException.badRequest("Selecione ao menos um contato para importar.");
        }

        List<WhatsAppContact> contacts = whatsAppClient.findContacts();
        Map<String, Client> byPhone = clientsByCanonicalPhone();

        int created = 0;
        int matched = 0;
        int skippedDuplicate = 0;
        int skippedFelipe = 0;
        int skippedInvalid = 0;
        Set<String> seenInBatch = new HashSet<>();

        for (WhatsAppContact contact : contacts) {
            String phone = importablePhone(contact);
            if (phone.isBlank() || !selected.contains(phone)) {
                continue;
            }
            if (contact.group() || WhatsAppPhones.isNonPersonalJid(contact.jid())) {
                skippedInvalid++;
                continue;
            }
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
                + " já cadastrado(s).";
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

    private Map<String, Client> clientsByCanonicalPhone() {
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
        return byPhone;
    }

    private Map<String, Candidate> importableCandidates(List<WhatsAppContact> contacts, Map<String, Client> byPhone) {
        Map<String, Candidate> importable = new LinkedHashMap<>();
        for (WhatsAppContact contact : contacts) {
            String phone = importablePhone(contact);
            if (phone.isBlank()) {
                continue;
            }
            if (contact.group() || WhatsAppPhones.isNonPersonalJid(contact.jid())) {
                continue;
            }
            if (!WhatsAppPhones.isImportablePhone(phone)) {
                continue;
            }
            if (WhatsAppPhones.isFelipeNumber(phone) || WhatsAppPhones.isFelipeNumber(contact.jid())) {
                continue;
            }
            Client existing = byPhone.get(phone);
            if (existing != null && existing.isActive()) {
                continue;
            }
            importable.putIfAbsent(phone, new Candidate(phone, displayName(contact.name(), phone)));
        }
        return importable;
    }

    private static String importablePhone(WhatsAppContact contact) {
        if (contact == null) {
            return "";
        }
        return WhatsAppPhones.phoneFromJid(contact.jid());
    }

    private static Set<String> canonicalSelection(List<String> selectedPhones) {
        Set<String> selected = new HashSet<>();
        if (selectedPhones == null) {
            return selected;
        }
        for (String raw : selectedPhones) {
            String phone = WhatsAppPhones.canonical(raw);
            if (!phone.isBlank()) {
                selected.add(phone);
            }
        }
        return selected;
    }

    private record Candidate(String phone, String name) {}
}
