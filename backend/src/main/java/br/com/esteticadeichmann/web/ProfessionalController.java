package br.com.esteticadeichmann.web;

import br.com.esteticadeichmann.service.ProfessionalService;
import br.com.esteticadeichmann.web.dto.ProfessionalDtos;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/professional")
public class ProfessionalController {

    private final ProfessionalService professionalService;

    public ProfessionalController(ProfessionalService professionalService) {
        this.professionalService = professionalService;
    }

    @GetMapping
    public ProfessionalDtos.ProfessionalResponse get() {
        return professionalService.get();
    }

    @PutMapping
    public ProfessionalDtos.ProfessionalResponse update(
            @Valid @RequestBody ProfessionalDtos.ProfessionalUpdateRequest request) {
        return professionalService.update(request);
    }

    @PostMapping("/blocks")
    public ProfessionalDtos.ProfessionalResponse addBlock(
            @Valid @RequestBody ProfessionalDtos.TimeBlockRequest request) {
        return professionalService.addBlock(request);
    }

    @DeleteMapping("/blocks/{blockId}")
    public ProfessionalDtos.ProfessionalResponse removeBlock(@PathVariable UUID blockId) {
        return professionalService.removeBlock(blockId);
    }
}
