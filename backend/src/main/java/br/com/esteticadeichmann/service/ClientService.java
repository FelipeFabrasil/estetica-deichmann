package br.com.esteticadeichmann.service;

import br.com.esteticadeichmann.domain.Appointment;
import br.com.esteticadeichmann.domain.Client;
import br.com.esteticadeichmann.repository.AppointmentRepository;
import br.com.esteticadeichmann.repository.ClientRepository;
import br.com.esteticadeichmann.web.ApiException;
import br.com.esteticadeichmann.web.dto.ClientDtos;
import br.com.esteticadeichmann.web.dto.PackageDtos;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ClientService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ClientRepository clientRepository;
    private final AppointmentRepository appointmentRepository;
    private final ClientPackageService clientPackageService;

    public ClientService(
            ClientRepository clientRepository,
            AppointmentRepository appointmentRepository,
            ClientPackageService clientPackageService) {
        this.clientRepository = clientRepository;
        this.appointmentRepository = appointmentRepository;
        this.clientPackageService = clientPackageService;
    }

    @Transactional(readOnly = true)
    public List<ClientDtos.ClientResponse> list(String q) {
        List<Client> clients = (q == null || q.isBlank())
                ? clientRepository.findAllByOrderByNameAsc()
                : clientRepository.search(q.trim());
        return clients.stream().map(this::toListItem).toList();
    }

    @Transactional(readOnly = true)
    public ClientDtos.ClientDetailResponse get(UUID id) {
        Client client = find(id);
        List<ClientDtos.HistoryItem> history = appointmentRepository.findByClientIdOrderByStartAtDesc(id).stream()
                .map(a -> new ClientDtos.HistoryItem(
                        a.getId(),
                        a.getStartAt().format(DATE_FMT),
                        a.getProcedure().getName(),
                        a.getStatus().name().toLowerCase().replace('_', '-'),
                        a.getTreatmentNotes(),
                        a.getNextRecommendation()))
                .toList();
        List<PackageDtos.ClientPackageResponse> packages = clientPackageService.list(id, null);
        return new ClientDtos.ClientDetailResponse(
                client.getId(),
                client.getName(),
                client.getWhatsapp(),
                client.getEmail(),
                client.getBirthDate(),
                client.getNotes(),
                history,
                packages);
    }

    @Transactional
    public ClientDtos.ClientResponse create(ClientDtos.ClientRequest request) {
        Client client = new Client();
        apply(client, request);
        return toListItem(clientRepository.save(client));
    }

    @Transactional
    public ClientDtos.ClientResponse update(UUID id, ClientDtos.ClientRequest request) {
        Client client = find(id);
        apply(client, request);
        return toListItem(clientRepository.save(client));
    }

    private Client find(UUID id) {
        return clientRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Cliente não encontrado"));
    }

    private void apply(Client client, ClientDtos.ClientRequest request) {
        client.setName(request.name().trim());
        client.setWhatsapp(request.whatsapp().trim());
        client.setEmail(blankToNull(request.email()));
        client.setBirthDate(request.birthDate());
        client.setNotes(blankToNull(request.notes()));
    }

    private ClientDtos.ClientResponse toListItem(Client client) {
        List<Appointment> history = appointmentRepository.findByClientIdOrderByStartAtDesc(client.getId());
        String last = null;
        if (!history.isEmpty()) {
            Appointment a = history.getFirst();
            last = a.getStartAt().format(DATE_FMT) + " " + a.getProcedure().getName();
        }
        return new ClientDtos.ClientResponse(
                client.getId(),
                client.getName(),
                client.getWhatsapp(),
                client.getEmail(),
                client.getBirthDate(),
                client.getNotes(),
                last);
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
