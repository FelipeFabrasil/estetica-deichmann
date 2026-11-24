package br.com.esteticadeichmann.service;

import br.com.esteticadeichmann.domain.Professional;
import br.com.esteticadeichmann.domain.TimeBlock;
import br.com.esteticadeichmann.domain.WorkHours;
import br.com.esteticadeichmann.repository.ProfessionalRepository;
import br.com.esteticadeichmann.web.ApiException;
import br.com.esteticadeichmann.web.dto.ProfessionalDtos;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProfessionalService {

    private final ProfessionalRepository professionalRepository;

    public ProfessionalService(ProfessionalRepository professionalRepository) {
        this.professionalRepository = professionalRepository;
    }

    @Transactional(readOnly = true)
    public List<ProfessionalDtos.ProfessionalResponse> list(Boolean activeOnly) {
        List<Professional> list = Boolean.TRUE.equals(activeOnly)
                ? professionalRepository.findByActiveTrueOrderByNameAsc()
                : professionalRepository.findAllByOrderByNameAsc();
        return list.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ProfessionalDtos.ProfessionalResponse get(UUID id) {
        return toResponse(find(id));
    }

    @Transactional
    public ProfessionalDtos.ProfessionalResponse create(ProfessionalDtos.ProfessionalRequest request) {
        Professional professional = new Professional();
        professional.setName(request.name().trim());
        professional.setActive(request.active() == null || request.active());
        applyWorkHours(professional, request.workHours(), true);
        return toResponse(professionalRepository.save(professional));
    }

    @Transactional
    public ProfessionalDtos.ProfessionalResponse update(UUID id, ProfessionalDtos.ProfessionalRequest request) {
        Professional professional = find(id);
        professional.setName(request.name().trim());
        if (request.active() != null) {
            professional.setActive(request.active());
        }
        applyWorkHours(professional, request.workHours(), false);
        return toResponse(professionalRepository.save(professional));
    }

    @Transactional
    public ProfessionalDtos.ProfessionalResponse deactivate(UUID id) {
        Professional professional = find(id);
        professional.setActive(false);
        return toResponse(professionalRepository.save(professional));
    }

    @Transactional
    public ProfessionalDtos.ProfessionalResponse addBlock(UUID id, ProfessionalDtos.TimeBlockRequest request) {
        if (!request.endAt().isAfter(request.startAt())) {
            throw ApiException.badRequest("Fim do bloqueio deve ser após o início");
        }
        Professional professional = find(id);
        TimeBlock block = new TimeBlock();
        block.setProfessional(professional);
        block.setStartAt(request.startAt());
        block.setEndAt(request.endAt());
        block.setReason(request.reason().trim());
        professional.getBlocks().add(block);
        return toResponse(professionalRepository.save(professional));
    }

    @Transactional
    public ProfessionalDtos.ProfessionalResponse removeBlock(UUID id, UUID blockId) {
        Professional professional = find(id);
        boolean removed = professional.getBlocks().removeIf(b -> b.getId().equals(blockId));
        if (!removed) {
            throw ApiException.notFound("Bloqueio não encontrado");
        }
        return toResponse(professionalRepository.save(professional));
    }

    @Transactional(readOnly = true)
    public Professional requireProfessional(UUID id) {
        return find(id);
    }

    @Transactional(readOnly = true)
    public Professional requireActiveProfessional(UUID id) {
        Professional professional = find(id);
        if (!professional.isActive()) {
            throw ApiException.badRequest("Profissional inativo");
        }
        return professional;
    }

    @Transactional(readOnly = true)
    public Professional requireFirstActiveOrAny() {
        return professionalRepository.findByActiveTrueOrderByNameAsc().stream()
                .findFirst()
                .or(() -> professionalRepository.findFirstByOrderByCreatedAtAsc())
                .orElseThrow(() -> ApiException.notFound("Profissional não cadastrado"));
    }

    private Professional find(UUID id) {
        return professionalRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Profissional não encontrado"));
    }

    private void applyWorkHours(
            Professional professional, List<ProfessionalDtos.WorkHoursDto> workHours, boolean createDefaults) {
        if (workHours == null) {
            if (createDefaults) {
                professional.getWorkHours().clear();
                for (int day = 1; day <= 5; day++) {
                    WorkHours hours = new WorkHours();
                    hours.setProfessional(professional);
                    hours.setDayOfWeek(day);
                    hours.setStartTime(LocalTime.of(9, 0));
                    hours.setEndTime(LocalTime.of(18, 0));
                    hours.setActive(true);
                    professional.getWorkHours().add(hours);
                }
            }
            return;
        }
        professional.getWorkHours().clear();
        for (ProfessionalDtos.WorkHoursDto dto : workHours) {
            if (dto.dayOfWeek() < 1 || dto.dayOfWeek() > 7) {
                throw ApiException.badRequest("Dia da semana inválido: " + dto.dayOfWeek());
            }
            if (dto.active() && dto.endTime().isBefore(dto.startTime())) {
                throw ApiException.badRequest("Horário de término deve ser após o início");
            }
            WorkHours hours = new WorkHours();
            hours.setProfessional(professional);
            hours.setDayOfWeek(dto.dayOfWeek());
            hours.setStartTime(dto.startTime());
            hours.setEndTime(dto.endTime());
            hours.setActive(dto.active());
            professional.getWorkHours().add(hours);
        }
    }

    private ProfessionalDtos.ProfessionalResponse toResponse(Professional professional) {
        var hours = professional.getWorkHours().stream()
                .sorted(Comparator.comparingInt(WorkHours::getDayOfWeek))
                .map(h -> new ProfessionalDtos.WorkHoursDto(
                        h.getDayOfWeek(), h.getStartTime(), h.getEndTime(), h.isActive()))
                .toList();
        var blocks = new ArrayList<>(professional.getBlocks());
        blocks.sort(Comparator.comparing(TimeBlock::getStartAt));
        var blockDtos = blocks.stream()
                .map(b -> new ProfessionalDtos.TimeBlockDto(b.getId(), b.getStartAt(), b.getEndAt(), b.getReason()))
                .toList();
        return new ProfessionalDtos.ProfessionalResponse(
                professional.getId(), professional.getName(), professional.isActive(), hours, blockDtos);
    }
}
