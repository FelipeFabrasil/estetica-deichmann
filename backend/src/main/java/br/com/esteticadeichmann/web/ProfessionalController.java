package br.com.esteticadeichmann.web;

import br.com.esteticadeichmann.service.ProfessionalService;
import br.com.esteticadeichmann.web.dto.ProfessionalDtos;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/professionals")
public class ProfessionalController {

    private final ProfessionalService professionalService;

    public ProfessionalController(ProfessionalService professionalService) {
        this.professionalService = professionalService;
    }

    @GetMapping
    public List<ProfessionalDtos.ProfessionalResponse> list(
            @RequestParam(required = false) Boolean active) {
        return professionalService.list(active);
    }

    @GetMapping("/{id}")
    public ProfessionalDtos.ProfessionalResponse get(@PathVariable UUID id) {
        return professionalService.get(id);
    }

    @PostMapping
    public ProfessionalDtos.ProfessionalResponse create(
            @Valid @RequestBody ProfessionalDtos.ProfessionalRequest request) {
        return professionalService.create(request);
    }

    @PutMapping("/{id}")
    public ProfessionalDtos.ProfessionalResponse update(
            @PathVariable UUID id, @Valid @RequestBody ProfessionalDtos.ProfessionalRequest request) {
        return professionalService.update(id, request);
    }

    @PostMapping("/{id}/deactivate")
    public ProfessionalDtos.ProfessionalResponse deactivate(@PathVariable UUID id) {
        return professionalService.deactivate(id);
    }

    @PostMapping("/{id}/blocks")
    public ProfessionalDtos.ProfessionalResponse addBlock(
            @PathVariable UUID id, @Valid @RequestBody ProfessionalDtos.TimeBlockRequest request) {
        return professionalService.addBlock(id, request);
    }

    @DeleteMapping("/{id}/blocks/{blockId}")
    public ProfessionalDtos.ProfessionalResponse removeBlock(
            @PathVariable UUID id, @PathVariable UUID blockId) {
        return professionalService.removeBlock(id, blockId);
    }
}
