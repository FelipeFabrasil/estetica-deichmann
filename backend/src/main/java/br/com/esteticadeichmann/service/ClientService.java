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
    private static final String DELETE_CANCEL_REASON = "Cliente excluído";

    private final ClientRepository clientRepository;
    private final AppointmentRepository appointmentRepository;
    private final ClientPackageService clientPackageService;
    private final AppointmentService appointmentService;

    public ClientService(
            ClientRepository clientRepository,
            AppointmentRepository appointmentRepository,
            ClientPackageService clientPackageService,
            AppointmentService appointmentService) {
        this.clientRepository = clientRepository;
        this.appointmentRepository = appointmentRepository;
        this.clientPackageService = clientPackageService;
        this.appointmentService = appointmentService;
    }

    @Transactional(readOnly = true)
    public List<ClientDtos.ClientResponse> list(String q) {
        List<Client> clients = (q == null || q.isBlank())
                ? clientRepository.findByActiveTrueOrderByNameAsc()
                : clientRepository.search(q.trim());
        return clients.stream().map(this::toListItem).toList();
    }

    @Transactional(readOnly = true)
    public ClientDtos.ClientDetailResponse get(UUID id) {
        Client client = findActive(id);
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
        client.setActive(true);
        return toListItem(clientRepository.save(client));
    }

    @Transactional
    public ClientDtos.ClientResponse update(UUID id, ClientDtos.ClientRequest request) {
        Client client = findActive(id);
        apply(client, request);
        return toListItem(clientRepository.save(client));
    }

    /**
     * Soft-deletes the client (active=false), cancels upcoming appointments, and pauses
     * active packages — keeps history without cascading hard deletes.
     */
    @Transactional
    public void delete(UUID id) {
        Client client = find(id);
        if (!client.isActive()) {
            return;
        }

        appointmentService.cancelUpcomingForClient(id, DELETE_CANCEL_REASON);

        for (PackageDtos.ClientPackageResponse pkg : clientPackageService.list(id, "ativo")) {
            clientPackageService.pause(pkg.id());
        }

        client.setActive(false);
        clientRepository.save(client);
    }

    private Client find(UUID id) {
        return clientRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Cliente não encontrado"));
    }

    private Client findActive(UUID id) {
        Client client = find(id);
        if (!client.isActive()) {
            throw ApiException.notFound("Cliente não encontrado");
        }
        return client;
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
