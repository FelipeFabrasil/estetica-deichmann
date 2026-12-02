package br.com.esteticadeichmann.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import br.com.esteticadeichmann.domain.Professional;
import br.com.esteticadeichmann.domain.WorkHours;
import br.com.esteticadeichmann.repository.ProfessionalRepository;
import br.com.esteticadeichmann.web.dto.ProfessionalDtos;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ProfessionalServiceTest {

    private ProfessionalRepository professionalRepository;
    private ProfessionalService service;
    private Professional professional;

    @BeforeEach
    void setUp() {
        professionalRepository = mock(ProfessionalRepository.class);
        service = new ProfessionalService(professionalRepository);

        professional = new Professional();
        professional.setId(UUID.randomUUID());
        professional.setName("Carolina Deichmann");
        professional.setWorkHours(new ArrayList<>());
        for (int day = 1; day <= 5; day++) {
            WorkHours hours = new WorkHours();
            hours.setId(UUID.randomUUID());
            hours.setProfessional(professional);
            hours.setDayOfWeek(day);
            hours.setStartTime(LocalTime.of(6, 0));
            hours.setEndTime(LocalTime.of(15, 0));
            hours.setActive(true);
            professional.getWorkHours().add(hours);
        }

        when(professionalRepository.findFirstByOrderByCreatedAtAsc())
                .thenReturn(Optional.of(professional));
        when(professionalRepository.save(any(Professional.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void update_reusesExistingWorkHourRows_forSameDays() {
        UUID mondayId = professional.getWorkHours().get(0).getId();
        List<ProfessionalDtos.WorkHoursDto> hours = List.of(
                new ProfessionalDtos.WorkHoursDto(1, LocalTime.of(7, 0), LocalTime.of(16, 0), true),
                new ProfessionalDtos.WorkHoursDto(2, LocalTime.of(6, 0), LocalTime.of(15, 0), true),
                new ProfessionalDtos.WorkHoursDto(3, LocalTime.of(6, 0), LocalTime.of(15, 0), true),
                new ProfessionalDtos.WorkHoursDto(4, LocalTime.of(6, 0), LocalTime.of(15, 0), true),
                new ProfessionalDtos.WorkHoursDto(5, LocalTime.of(6, 0), LocalTime.of(15, 0), true),
                new ProfessionalDtos.WorkHoursDto(6, LocalTime.of(9, 0), LocalTime.of(12, 0), false),
                new ProfessionalDtos.WorkHoursDto(7, LocalTime.of(9, 0), LocalTime.of(12, 0), false));

        ProfessionalDtos.ProfessionalResponse response = service.update(
                new ProfessionalDtos.ProfessionalUpdateRequest("Carolina Deichmann", hours));

        assertEquals(7, professional.getWorkHours().size());
        WorkHours monday = professional.getWorkHours().stream()
                .filter(h -> h.getDayOfWeek() == 1)
                .findFirst()
                .orElseThrow();
        assertSame(mondayId, monday.getId());
        assertEquals(LocalTime.of(7, 0), monday.getStartTime());
        assertEquals(LocalTime.of(16, 0), monday.getEndTime());
        assertEquals(7, response.workHours().size());
        assertTrue(response.workHours().stream().anyMatch(h -> h.dayOfWeek() == 6 && !h.active()));
    }
}
