package br.com.esteticadeichmann.web;

import br.com.esteticadeichmann.service.ProcedureService;
import br.com.esteticadeichmann.web.dto.ProcedureDtos;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/procedures")
public class ProcedureController {

    private final ProcedureService procedureService;

    public ProcedureController(ProcedureService procedureService) {
        this.procedureService = procedureService;
    }

    @GetMapping
    public List<ProcedureDtos.ProcedureResponse> list(
            @RequestParam(required = false) Boolean active) {
        return procedureService.list(active);
    }

    @GetMapping("/{id}")
    public ProcedureDtos.ProcedureResponse get(@PathVariable UUID id) {
        return procedureService.get(id);
    }

    @PostMapping
    public ProcedureDtos.ProcedureResponse create(@Valid @RequestBody ProcedureDtos.ProcedureRequest request) {
        return procedureService.create(request);
    }

    @PutMapping("/{id}")
    public ProcedureDtos.ProcedureResponse update(
            @PathVariable UUID id, @Valid @RequestBody ProcedureDtos.ProcedureRequest request) {
        return procedureService.update(id, request);
    }

    @PostMapping("/{id}/deactivate")
    public ProcedureDtos.ProcedureResponse deactivate(@PathVariable UUID id) {
        return procedureService.deactivate(id);
    }
}
