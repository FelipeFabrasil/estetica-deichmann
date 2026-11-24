package br.com.esteticadeichmann.service;

import br.com.esteticadeichmann.domain.PackageTemplate;
import br.com.esteticadeichmann.domain.Procedure;
import br.com.esteticadeichmann.repository.PackageTemplateRepository;
import br.com.esteticadeichmann.repository.ProcedureRepository;
import br.com.esteticadeichmann.web.ApiException;
import br.com.esteticadeichmann.web.dto.PackageDtos;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PackageTemplateService {

    private final PackageTemplateRepository packageTemplateRepository;
    private final ProcedureRepository procedureRepository;

    public PackageTemplateService(
            PackageTemplateRepository packageTemplateRepository, ProcedureRepository procedureRepository) {
        this.packageTemplateRepository = packageTemplateRepository;
        this.procedureRepository = procedureRepository;
    }

    @Transactional(readOnly = true)
    public List<PackageDtos.PackageTemplateResponse> list(Boolean activeOnly) {
        List<PackageTemplate> list = Boolean.TRUE.equals(activeOnly)
                ? packageTemplateRepository.findByActiveTrueOrderByNameAsc()
                : packageTemplateRepository.findAllByOrderByNameAsc();
        return list.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public PackageDtos.PackageTemplateResponse get(UUID id) {
        return toResponse(find(id));
    }

    @Transactional
    public PackageDtos.PackageTemplateResponse create(PackageDtos.PackageTemplateRequest request) {
        PackageTemplate template = new PackageTemplate();
        apply(template, request);
        return toResponse(packageTemplateRepository.save(template));
    }

    @Transactional
    public PackageDtos.PackageTemplateResponse update(UUID id, PackageDtos.PackageTemplateRequest request) {
        PackageTemplate template = find(id);
        apply(template, request);
        return toResponse(packageTemplateRepository.save(template));
    }

    @Transactional
    public PackageDtos.PackageTemplateResponse deactivate(UUID id) {
        PackageTemplate template = find(id);
        template.setActive(false);
        return toResponse(packageTemplateRepository.save(template));
    }

    PackageTemplate find(UUID id) {
        return packageTemplateRepository
                .findById(id)
                .orElseThrow(() -> ApiException.notFound("Pacote não encontrado"));
    }

    private void apply(PackageTemplate template, PackageDtos.PackageTemplateRequest request) {
        template.setName(request.name().trim());
        template.setSessionCount(request.sessionCount());
        template.setProcedure(resolveProcedure(request.procedureId()));
        template.setNotes(blankToNull(request.notes()));
        template.setActive(request.active() == null || request.active());
    }

    private Procedure resolveProcedure(UUID procedureId) {
        if (procedureId == null) {
            return null;
        }
        return procedureRepository
                .findById(procedureId)
                .orElseThrow(() -> ApiException.badRequest("Procedimento não encontrado"));
    }

    private PackageDtos.PackageTemplateResponse toResponse(PackageTemplate template) {
        Procedure procedure = template.getProcedure();
        return new PackageDtos.PackageTemplateResponse(
                template.getId(),
                template.getName(),
                template.getSessionCount(),
                procedure == null ? null : procedure.getId(),
                procedure == null ? null : procedure.getName(),
                template.getNotes(),
                template.isActive());
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
