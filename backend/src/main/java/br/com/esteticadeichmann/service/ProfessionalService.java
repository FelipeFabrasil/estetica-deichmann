package br.com.esteticadeichmann.service;

import br.com.esteticadeichmann.domain.Professional;
import br.com.esteticadeichmann.domain.TimeBlock;
import br.com.esteticadeichmann.domain.WorkHours;
import br.com.esteticadeichmann.repository.ProfessionalRepository;
import br.com.esteticadeichmann.web.ApiException;
import br.com.esteticadeichmann.web.dto.ProfessionalDtos;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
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
    public ProfessionalDtos.ProfessionalResponse get() {
        return toResponse(requireProfessional());
    }

    @Transactional
    public ProfessionalDtos.ProfessionalResponse update(ProfessionalDtos.ProfessionalUpdateRequest request) {
        Professional professional = requireProfessional();
        professional.setName(request.name().trim());
        // Update work hours in place. clear()+re-insert races Hibernate flush order against the
        // unique (professional_id, day_of_week) constraint and 500s on PUT /api/professional.
        Map<Integer, WorkHours> existingByDay = new HashMap<>();
        for (WorkHours hours : professional.getWorkHours()) {
            existingByDay.putIfAbsent(hours.getDayOfWeek(), hours);
        }
        Set<Integer> keepDays = new HashSet<>();
        if (request.workHours() != null) {
            for (ProfessionalDtos.WorkHoursDto dto : request.workHours()) {
                if (dto.dayOfWeek() < 1 || dto.dayOfWeek() > 7) {
                    throw ApiException.badRequest("Dia da semana inválido: " + dto.dayOfWeek());
                }
                if (dto.active() && dto.endTime().isBefore(dto.startTime())) {
                    throw ApiException.badRequest("Horário de término deve ser após o início");
                }
                if (!keepDays.add(dto.dayOfWeek())) {
                    throw ApiException.badRequest("Dia da semana duplicado: " + dto.dayOfWeek());
                }
                WorkHours hours = existingByDay.get(dto.dayOfWeek());
                if (hours == null) {
                    hours = new WorkHours();
                    hours.setProfessional(professional);
                    hours.setDayOfWeek(dto.dayOfWeek());
                    professional.getWorkHours().add(hours);
                }
                hours.setStartTime(dto.startTime());
                hours.setEndTime(dto.endTime());
                hours.setActive(dto.active());
            }
        }
        professional.getWorkHours().removeIf(h -> !keepDays.contains(h.getDayOfWeek()));
        return toResponse(professionalRepository.save(professional));
    }

    @Transactional
    public ProfessionalDtos.ProfessionalResponse addBlock(ProfessionalDtos.TimeBlockRequest request) {
        if (!request.endAt().isAfter(request.startAt())) {
            throw ApiException.badRequest("Fim do bloqueio deve ser após o início");
        }
        Professional professional = requireProfessional();
        TimeBlock block = new TimeBlock();
        block.setProfessional(professional);
        block.setStartAt(request.startAt());
        block.setEndAt(request.endAt());
        block.setReason(request.reason().trim());
        professional.getBlocks().add(block);
        return toResponse(professionalRepository.save(professional));
    }

    @Transactional
    public ProfessionalDtos.ProfessionalResponse removeBlock(UUID blockId) {
        Professional professional = requireProfessional();
        boolean removed = professional.getBlocks().removeIf(b -> b.getId().equals(blockId));
        if (!removed) {
            throw ApiException.notFound("Bloqueio não encontrado");
        }
        return toResponse(professionalRepository.save(professional));
    }

    @Transactional(readOnly = true)
    public Professional requireProfessional() {
        return professionalRepository.findFirstByOrderByCreatedAtAsc()
                .orElseThrow(() -> ApiException.notFound("Profissional não cadastrado"));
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
                professional.getId(), professional.getName(), hours, blockDtos);
    }
}
