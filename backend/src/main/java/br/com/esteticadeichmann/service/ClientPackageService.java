package br.com.esteticadeichmann.service;

import br.com.esteticadeichmann.config.AppProperties;
import br.com.esteticadeichmann.domain.Client;
import br.com.esteticadeichmann.domain.ClientPackage;
import br.com.esteticadeichmann.domain.ClientPackageStatus;
import br.com.esteticadeichmann.domain.PackageTemplate;
import br.com.esteticadeichmann.domain.Procedure;
import br.com.esteticadeichmann.repository.ClientPackageRepository;
import br.com.esteticadeichmann.repository.ClientRepository;
import br.com.esteticadeichmann.web.ApiException;
import br.com.esteticadeichmann.web.dto.PackageDtos;
import br.com.esteticadeichmann.whatsapp.EvolutionWhatsAppClient;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ClientPackageService {

    private static final String DEFAULT_REMIND_BODY =
            "Oi {nome}! Passando pra saber se quer retomar o pacote {pacote} na Estética Deichmann. "
                    + "Quando puder, me responde por aqui 😊";

    private final ClientPackageRepository clientPackageRepository;
    private final ClientRepository clientRepository;
    private final PackageTemplateService packageTemplateService;
    private final EvolutionWhatsAppClient whatsAppClient;
    private final AppProperties properties;
    private final Clock clock;

    public ClientPackageService(
            ClientPackageRepository clientPackageRepository,
            ClientRepository clientRepository,
            PackageTemplateService packageTemplateService,
            EvolutionWhatsAppClient whatsAppClient,
            AppProperties properties,
            Clock clock) {
        this.clientPackageRepository = clientPackageRepository;
        this.clientRepository = clientRepository;
        this.packageTemplateService = packageTemplateService;
        this.whatsAppClient = whatsAppClient;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<PackageDtos.ClientPackageResponse> list(UUID clientId, String statusFilter) {
        List<ClientPackage> packages;
        if (clientId != null && statusFilter != null && !statusFilter.isBlank()) {
            packages = clientPackageRepository.findByClientIdAndStatusOrderByStartedAtDesc(
                    clientId, parseStatus(statusFilter));
        } else if (clientId != null) {
            packages = clientPackageRepository.findByClientIdOrderByStartedAtDesc(clientId);
        } else if (statusFilter != null && !statusFilter.isBlank()) {
            packages = clientPackageRepository.findByStatusOrderByStartedAtDesc(parseStatus(statusFilter));
        } else {
            packages = clientPackageRepository.findAllFetchedOrderByStartedAtDesc();
        }
        return packages.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public PackageDtos.ClientPackageResponse get(UUID id) {
        return toResponse(find(id));
    }

    @Transactional(readOnly = true)
    public PackageDtos.FollowUpResponse followUp(Integer minDaysPaused) {
        int threshold = minDaysPaused == null || minDaysPaused < 1
                ? properties.getPackages().getPausedFollowUpDays()
                : minDaysPaused;
        LocalDateTime pausedBefore = LocalDateTime.now(clock).minusDays(threshold);
        List<PackageDtos.ClientPackageResponse> items = clientPackageRepository
                .findPausedFollowUp(ClientPackageStatus.PAUSED, pausedBefore)
                .stream()
                .map(this::toResponse)
                .toList();
        return new PackageDtos.FollowUpResponse(threshold, items.size(), items);
    }

    @Transactional(readOnly = true)
    public long followUpCount(Integer minDaysPaused) {
        int threshold = minDaysPaused == null || minDaysPaused < 1
                ? properties.getPackages().getPausedFollowUpDays()
                : minDaysPaused;
        LocalDateTime pausedBefore = LocalDateTime.now(clock).minusDays(threshold);
        return clientPackageRepository.countByStatusAndPausedAtLessThanEqual(
                ClientPackageStatus.PAUSED, pausedBefore);
    }

    @Transactional
    public PackageDtos.ClientPackageResponse create(PackageDtos.ClientPackageRequest request) {
        Client client = clientRepository
                .findById(request.clientId())
                .orElseThrow(() -> ApiException.badRequest("Cliente não encontrado"));
        if (!client.isActive()) {
            throw ApiException.badRequest("Cliente excluído");
        }
        PackageTemplate template = packageTemplateService.find(request.packageTemplateId());
        if (!template.isActive()) {
            throw ApiException.badRequest("Pacote inativo — escolha outro modelo");
        }

        ClientPackage contract = new ClientPackage();
        contract.setClient(client);
        contract.setPackageTemplate(template);
        contract.setStatus(ClientPackageStatus.ACTIVE);
        contract.setStartedAt(request.startedAt() == null ? LocalDate.now(clock) : request.startedAt());
        contract.setSessionsTotal(template.getSessionCount());
        int used = request.sessionsUsed() == null ? 0 : request.sessionsUsed();
        if (used > template.getSessionCount()) {
            throw ApiException.badRequest("Sessões usadas não podem exceder o total do pacote");
        }
        contract.setSessionsUsed(used);
        contract.setNotes(blankToNull(request.notes()));
        maybeComplete(contract);
        return toResponse(clientPackageRepository.save(contract));
    }

    @Transactional
    public PackageDtos.ClientPackageResponse update(UUID id, PackageDtos.ClientPackageUpdateRequest request) {
        ClientPackage contract = find(id);
        if (request.sessionsTotal() != null) {
            contract.setSessionsTotal(request.sessionsTotal());
        }
        if (request.sessionsUsed() != null) {
            if (request.sessionsUsed() > contract.getSessionsTotal()) {
                throw ApiException.badRequest("Sessões usadas não podem exceder o total");
            }
            contract.setSessionsUsed(request.sessionsUsed());
        }
        if (request.notes() != null) {
            contract.setNotes(blankToNull(request.notes()));
        }
        maybeComplete(contract);
        return toResponse(clientPackageRepository.save(contract));
    }

    @Transactional
    public PackageDtos.ClientPackageResponse pause(UUID id) {
        ClientPackage contract = find(id);
        if (contract.getStatus() == ClientPackageStatus.COMPLETED) {
            throw ApiException.badRequest("Pacote já concluído");
        }
        if (contract.getStatus() == ClientPackageStatus.PAUSED) {
            return toResponse(contract);
        }
        contract.setStatus(ClientPackageStatus.PAUSED);
        contract.setPausedAt(LocalDateTime.now(clock));
        return toResponse(clientPackageRepository.save(contract));
    }

    @Transactional
    public PackageDtos.ClientPackageResponse resume(UUID id) {
        ClientPackage contract = find(id);
        if (contract.getStatus() == ClientPackageStatus.COMPLETED) {
            throw ApiException.badRequest("Pacote já concluído");
        }
        if (contract.getStatus() == ClientPackageStatus.ACTIVE) {
            return toResponse(contract);
        }
        contract.setStatus(ClientPackageStatus.ACTIVE);
        contract.setPausedAt(null);
        return toResponse(clientPackageRepository.save(contract));
    }

    @Transactional
    public PackageDtos.RemindResponse remind(UUID id, PackageDtos.RemindRequest request) {
        ClientPackage contract = find(id);
        if (contract.getStatus() != ClientPackageStatus.PAUSED) {
            throw ApiException.badRequest("Só dá pra lembrar pacotes pausados");
        }
        String template = request == null || request.message() == null || request.message().isBlank()
                ? DEFAULT_REMIND_BODY
                : request.message().trim();
        String firstName = firstName(contract.getClient().getName());
        String body = template
                .replace("{nome}", firstName)
                .replace("{pacote}", contract.getPackageTemplate().getName());
        EvolutionWhatsAppClient.SendResult result =
                whatsAppClient.sendText(contract.getClient().getWhatsapp(), body);
        if (!result.success()) {
            return new PackageDtos.RemindResponse(false, result.stubbed(), result.error(), body);
        }
        return new PackageDtos.RemindResponse(
                true, result.stubbed(), result.stubbed() ? "stub: Evolution API não configurada" : null, body);
    }

    private void maybeComplete(ClientPackage contract) {
        if (contract.getSessionsUsed() != null
                && contract.getSessionsTotal() != null
                && contract.getSessionsUsed() >= contract.getSessionsTotal()
                && contract.getStatus() != ClientPackageStatus.PAUSED) {
            contract.setStatus(ClientPackageStatus.COMPLETED);
            contract.setPausedAt(null);
        }
    }

    private ClientPackage find(UUID id) {
        return clientPackageRepository
                .findById(id)
                .orElseThrow(() -> ApiException.notFound("Pacote do cliente não encontrado"));
    }

    private ClientPackageStatus parseStatus(String raw) {
        String normalized = raw.trim().toLowerCase(Locale.ROOT).replace('-', '_');
        return switch (normalized) {
            case "ativo", "active" -> ClientPackageStatus.ACTIVE;
            case "pausado", "paused" -> ClientPackageStatus.PAUSED;
            case "concluido", "completed" -> ClientPackageStatus.COMPLETED;
            default -> throw ApiException.badRequest("Status inválido: " + raw);
        };
    }

    PackageDtos.ClientPackageResponse toResponse(ClientPackage contract) {
        Client client = contract.getClient();
        PackageTemplate template = contract.getPackageTemplate();
        Procedure procedure = template.getProcedure();
        Integer daysPaused = null;
        if (contract.getStatus() == ClientPackageStatus.PAUSED && contract.getPausedAt() != null) {
            daysPaused = (int) ChronoUnit.DAYS.between(contract.getPausedAt().toLocalDate(), LocalDate.now(clock));
        }
        return new PackageDtos.ClientPackageResponse(
                contract.getId(),
                client.getId(),
                client.getName(),
                client.getWhatsapp(),
                template.getId(),
                template.getName(),
                procedure == null ? null : procedure.getId(),
                procedure == null ? null : procedure.getName(),
                statusLabel(contract.getStatus()),
                contract.getStartedAt(),
                contract.getPausedAt(),
                contract.getSessionsTotal(),
                contract.getSessionsUsed(),
                daysPaused,
                contract.getNotes());
    }

    private String statusLabel(ClientPackageStatus status) {
        return switch (status) {
            case ACTIVE -> "ativo";
            case PAUSED -> "pausado";
            case COMPLETED -> "concluido";
        };
    }

    private String firstName(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            return "cliente";
        }
        return fullName.trim().split("\\s+")[0];
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
