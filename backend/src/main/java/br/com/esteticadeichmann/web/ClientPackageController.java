package br.com.esteticadeichmann.web;

import br.com.esteticadeichmann.service.ClientPackageService;
import br.com.esteticadeichmann.web.dto.PackageDtos;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/client-packages")
public class ClientPackageController {

    private final ClientPackageService clientPackageService;

    public ClientPackageController(ClientPackageService clientPackageService) {
        this.clientPackageService = clientPackageService;
    }

    @GetMapping
    public List<PackageDtos.ClientPackageResponse> list(
            @RequestParam(required = false) UUID clientId, @RequestParam(required = false) String status) {
        return clientPackageService.list(clientId, status);
    }

    @GetMapping("/follow-up")
    public PackageDtos.FollowUpResponse followUp(@RequestParam(required = false) Integer minDaysPaused) {
        return clientPackageService.followUp(minDaysPaused);
    }

    @GetMapping("/follow-up/count")
    public Map<String, Object> followUpCount(@RequestParam(required = false) Integer minDaysPaused) {
        long count = clientPackageService.followUpCount(minDaysPaused);
        return Map.of("count", count);
    }

    @GetMapping("/{id}")
    public PackageDtos.ClientPackageResponse get(@PathVariable UUID id) {
        return clientPackageService.get(id);
    }

    @PostMapping
    public PackageDtos.ClientPackageResponse create(@Valid @RequestBody PackageDtos.ClientPackageRequest request) {
        return clientPackageService.create(request);
    }

    @PutMapping("/{id}")
    public PackageDtos.ClientPackageResponse update(
            @PathVariable UUID id, @Valid @RequestBody PackageDtos.ClientPackageUpdateRequest request) {
        return clientPackageService.update(id, request);
    }

    @PostMapping("/{id}/pause")
    public PackageDtos.ClientPackageResponse pause(@PathVariable UUID id) {
        return clientPackageService.pause(id);
    }

    @PostMapping("/{id}/resume")
    public PackageDtos.ClientPackageResponse resume(@PathVariable UUID id) {
        return clientPackageService.resume(id);
    }

    @PostMapping("/{id}/remind")
    public PackageDtos.RemindResponse remind(
            @PathVariable UUID id, @RequestBody(required = false) PackageDtos.RemindRequest request) {
        return clientPackageService.remind(id, request);
    }
}
