package br.com.esteticadeichmann.web;

import br.com.esteticadeichmann.service.PackageTemplateService;
import br.com.esteticadeichmann.web.dto.PackageDtos;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/packages")
public class PackageTemplateController {

    private final PackageTemplateService packageTemplateService;

    public PackageTemplateController(PackageTemplateService packageTemplateService) {
        this.packageTemplateService = packageTemplateService;
    }

    @GetMapping
    public List<PackageDtos.PackageTemplateResponse> list(@RequestParam(required = false) Boolean active) {
        return packageTemplateService.list(active);
    }

    @GetMapping("/{id}")
    public PackageDtos.PackageTemplateResponse get(@PathVariable UUID id) {
        return packageTemplateService.get(id);
    }

    @PostMapping
    public PackageDtos.PackageTemplateResponse create(@Valid @RequestBody PackageDtos.PackageTemplateRequest request) {
        return packageTemplateService.create(request);
    }

    @PutMapping("/{id}")
    public PackageDtos.PackageTemplateResponse update(
            @PathVariable UUID id, @Valid @RequestBody PackageDtos.PackageTemplateRequest request) {
        return packageTemplateService.update(id, request);
    }

    @PostMapping("/{id}/deactivate")
    public PackageDtos.PackageTemplateResponse deactivate(@PathVariable UUID id) {
        return packageTemplateService.deactivate(id);
    }
}
