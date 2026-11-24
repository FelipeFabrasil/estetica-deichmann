package br.com.esteticadeichmann.web;

import br.com.esteticadeichmann.service.AppointmentService;
import br.com.esteticadeichmann.web.dto.AppointmentDtos;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/appointments")
public class AppointmentController {

    private final AppointmentService appointmentService;

    public AppointmentController(AppointmentService appointmentService) {
        this.appointmentService = appointmentService;
    }

    @GetMapping("/agenda")
    public AppointmentDtos.AgendaResponse agenda(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) UUID professionalId) {
        return appointmentService.agenda(from, to, professionalId);
    }

    @GetMapping("/{id}")
    public AppointmentDtos.AppointmentResponse get(@PathVariable UUID id) {
        return appointmentService.get(id);
    }

    @PostMapping
    public AppointmentDtos.AppointmentResponse create(
            @Valid @RequestBody AppointmentDtos.AppointmentRequest request) {
        return appointmentService.create(request);
    }

    @PutMapping("/{id}")
    public AppointmentDtos.AppointmentResponse update(
            @PathVariable UUID id, @Valid @RequestBody AppointmentDtos.AppointmentRequest request) {
        return appointmentService.update(id, request);
    }

    @PostMapping("/{id}/confirm")
    public AppointmentDtos.AppointmentResponse confirm(@PathVariable UUID id) {
        return appointmentService.confirm(id);
    }

    @PostMapping("/{id}/complete")
    public AppointmentDtos.AppointmentResponse complete(
            @PathVariable UUID id, @RequestBody(required = false) AppointmentDtos.CompleteRequest request) {
        return appointmentService.complete(
                id, request == null ? new AppointmentDtos.CompleteRequest(null, null) : request);
    }

    @PostMapping("/{id}/cancel")
    public AppointmentDtos.AppointmentResponse cancel(
            @PathVariable UUID id, @RequestBody(required = false) AppointmentDtos.CancelRequest request) {
        return appointmentService.cancel(id, request);
    }

    @PostMapping("/{id}/no-show")
    public AppointmentDtos.AppointmentResponse noShow(@PathVariable UUID id) {
        return appointmentService.noShow(id);
    }
}
