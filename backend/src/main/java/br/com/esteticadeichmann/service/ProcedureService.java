package br.com.esteticadeichmann.service;

import br.com.esteticadeichmann.domain.Procedure;
import br.com.esteticadeichmann.repository.AppointmentRepository;
import br.com.esteticadeichmann.repository.ProcedureRepository;
import br.com.esteticadeichmann.web.ApiException;
import br.com.esteticadeichmann.web.dto.ProcedureDtos;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProcedureService {

    private final ProcedureRepository procedureRepository;
    private final AppointmentRepository appointmentRepository;

    public ProcedureService(ProcedureRepository procedureRepository, AppointmentRepository appointmentRepository) {
        this.procedureRepository = procedureRepository;
        this.appointmentRepository = appointmentRepository;
    }

    @Transactional(readOnly = true)
    public List<ProcedureDtos.ProcedureResponse> list(Boolean activeOnly) {
        List<Procedure> list = Boolean.TRUE.equals(activeOnly)
                ? procedureRepository.findByActiveTrueOrderByNameAsc()
                : procedureRepository.findAllByOrderByNameAsc();
        return list.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ProcedureDtos.ProcedureResponse get(UUID id) {
        return toResponse(find(id));
    }

    @Transactional
    public ProcedureDtos.ProcedureResponse create(ProcedureDtos.ProcedureRequest request) {
        Procedure procedure = new Procedure();
        apply(procedure, request);
        return toResponse(procedureRepository.save(procedure));
    }

    @Transactional
    public ProcedureDtos.ProcedureResponse update(UUID id, ProcedureDtos.ProcedureRequest request) {
        Procedure procedure = find(id);
        apply(procedure, request);
        return toResponse(procedureRepository.save(procedure));
    }

    @Transactional
    public ProcedureDtos.ProcedureResponse deactivate(UUID id) {
        Procedure procedure = find(id);
        if (appointmentRepository.countByProcedureId(id) > 0 && !procedure.isActive()) {
            // already inactive
        }
        procedure.setActive(false);
        return toResponse(procedureRepository.save(procedure));
    }

    private Procedure find(UUID id) {
        return procedureRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Procedimento não encontrado"));
    }

    private void apply(Procedure procedure, ProcedureDtos.ProcedureRequest request) {
        procedure.setName(request.name().trim());
        procedure.setCategory(request.category() == null || request.category().isBlank() ? null : request.category().trim());
        procedure.setDurationMinutes(request.durationMinutes());
        procedure.setBasePrice(request.basePrice());
        procedure.setActive(request.active() == null || request.active());
        procedure.setInternalNotes(request.internalNotes() == null || request.internalNotes().isBlank()
                ? null
                : request.internalNotes().trim());
    }

    private ProcedureDtos.ProcedureResponse toResponse(Procedure procedure) {
        return new ProcedureDtos.ProcedureResponse(
                procedure.getId(),
                procedure.getName(),
                procedure.getCategory(),
                procedure.getDurationMinutes(),
                procedure.getBasePrice(),
                procedure.isActive(),
                procedure.getInternalNotes());
    }
}
