package br.com.esteticadeichmann.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.esteticadeichmann.domain.Appointment;
import br.com.esteticadeichmann.domain.AppointmentStatus;
import br.com.esteticadeichmann.domain.Client;
import br.com.esteticadeichmann.domain.Procedure;
import br.com.esteticadeichmann.domain.ReminderSettings;
import br.com.esteticadeichmann.domain.ReminderStatus;
import br.com.esteticadeichmann.repository.AppointmentRepository;
import br.com.esteticadeichmann.repository.ClientRepository;
import br.com.esteticadeichmann.repository.ReminderSettingsRepository;
import br.com.esteticadeichmann.whatsapp.EvolutionWhatsAppClient;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ReminderServiceTest {

    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");

    private AppointmentRepository appointmentRepository;
    private ReminderSettingsRepository reminderSettingsRepository;
    private ClientRepository clientRepository;
    private EvolutionWhatsAppClient whatsAppClient;
    private Clock clock;
    private ReminderService service;

    @BeforeEach
    void setUp() {
        appointmentRepository = mock(AppointmentRepository.class);
        reminderSettingsRepository = mock(ReminderSettingsRepository.class);
        clientRepository = mock(ClientRepository.class);
        whatsAppClient = mock(EvolutionWhatsAppClient.class);
        // 2026-12-02 12:21 America/Sao_Paulo — Felipe's report window
        clock = Clock.fixed(Instant.parse("2026-12-02T15:21:00Z"), ZONE);
        service = new ReminderService(
                appointmentRepository,
                reminderSettingsRepository,
                clientRepository,
                whatsAppClient,
                clock);
    }

    @Test
    void computeScheduledFor_sameDayMorning() {
        ReminderSettings settings = settings(0, LocalTime.of(12, 20));
        LocalDateTime start = LocalDateTime.of(2026, 12, 2, 13, 30);
        assertEquals(LocalDateTime.of(2026, 12, 2, 12, 20), ReminderService.computeScheduledFor(start, settings));
    }

    @Test
    void scheduleReminder_pastSendTime_stillPendingForAsapCron() {
        ReminderSettings settings = settings(0, LocalTime.of(12, 20));
        when(reminderSettingsRepository.findSingleton()).thenReturn(Optional.of(settings));

        Appointment appointment = appointment(LocalDateTime.of(2026, 12, 2, 13, 30));
        service.scheduleReminder(appointment);

        assertEquals(ReminderStatus.PENDENTE, appointment.getReminderStatus());
        assertEquals(LocalDateTime.of(2026, 12, 2, 12, 20), appointment.getReminderScheduledFor());
    }

    @Test
    void scheduleReminder_afterAppointmentStarted_marksNa() {
        ReminderSettings settings = settings(0, LocalTime.of(9, 0));
        when(reminderSettingsRepository.findSingleton()).thenReturn(Optional.of(settings));

        Appointment appointment = appointment(LocalDateTime.of(2026, 12, 2, 12, 0));
        service.scheduleReminder(appointment);

        assertEquals(ReminderStatus.NA, appointment.getReminderStatus());
        assertNull(appointment.getReminderScheduledFor());
    }

    @Test
    void processDueReminders_sendsPastScheduledPending() {
        Appointment appointment = appointment(LocalDateTime.of(2026, 12, 2, 13, 30));
        appointment.setReminderStatus(ReminderStatus.PENDENTE);
        appointment.setReminderScheduledFor(LocalDateTime.of(2026, 12, 2, 12, 20));
        appointment.getClient().setWhatsapp("11999999999");
        appointment.getClient().setName("Aline");
        appointment.getProcedure().setName("Limpeza");

        when(appointmentRepository.findDueReminders(eq(LocalDateTime.of(2026, 12, 2, 12, 21)), any()))
                .thenReturn(List.of(appointment));
        when(whatsAppClient.sendText(any(), any())).thenReturn(EvolutionWhatsAppClient.SendResult.ok());

        service.processDueReminders();

        assertEquals(ReminderStatus.ENVIADO, appointment.getReminderStatus());
        verify(whatsAppClient).sendText(eq("11999999999"), any());
        verify(appointmentRepository).save(appointment);
    }

    @Test
    void processDueReminders_usesRecipientOverride() {
        Appointment appointment = appointment(LocalDateTime.of(2026, 12, 2, 13, 30));
        appointment.setReminderStatus(ReminderStatus.PENDENTE);
        appointment.setReminderScheduledFor(LocalDateTime.of(2026, 12, 2, 12, 20));

        Client other = new Client();
        other.setId(UUID.randomUUID());
        other.setName("Maria");
        other.setWhatsapp("11888888888");
        appointment.setReminderRecipient(other);

        when(appointmentRepository.findDueReminders(eq(LocalDateTime.of(2026, 12, 2, 12, 21)), any()))
                .thenReturn(List.of(appointment));
        when(whatsAppClient.sendText(any(), any())).thenReturn(EvolutionWhatsAppClient.SendResult.ok());

        service.processDueReminders();

        verify(whatsAppClient).sendText(eq("11888888888"), any());
        assertEquals(ReminderStatus.ENVIADO, appointment.getReminderStatus());
    }

    @Test
    void resend_persistsSelectedRecipient() {
        Appointment appointment = appointment(LocalDateTime.of(2026, 12, 2, 13, 30));
        appointment.setReminderStatus(ReminderStatus.FALHOU);
        when(appointmentRepository.findById(appointment.getId())).thenReturn(Optional.of(appointment));

        Client other = new Client();
        other.setId(UUID.randomUUID());
        other.setName("Maria");
        other.setWhatsapp("11888888888");
        when(clientRepository.findById(other.getId())).thenReturn(Optional.of(other));
        when(whatsAppClient.sendText(any(), any())).thenReturn(EvolutionWhatsAppClient.SendResult.ok());

        var response = service.resend(
                appointment.getId(),
                new br.com.esteticadeichmann.web.dto.AppointmentDtos.ReminderResendRequest(other.getId()));

        assertEquals(other.getId(), appointment.getReminderRecipient().getId());
        assertEquals("Maria", response.recipientClientName());
        assertEquals("11888888888", response.recipientWhatsapp());
        verify(whatsAppClient).sendText(eq("11888888888"), any());
    }

    @Test
    void list_defaultsNullDateBoundsToConcreteTimestamps() {
        Appointment appointment = appointment(LocalDateTime.of(2026, 12, 3, 10, 0));
        when(appointmentRepository.findReminders(
                        eq(ReminderStatus.PENDENTE),
                        eq(LocalDateTime.of(1970, 1, 1, 0, 0)),
                        eq(LocalDateTime.of(2099, 12, 31, 23, 59, 59))))
                .thenReturn(List.of(appointment));

        var result = service.list("pendente", null, null);

        assertEquals(1, result.size());
        assertEquals(appointment.getId(), result.get(0).appointmentId());
        assertEquals(appointment.getClient().getId(), result.get(0).recipientClientId());
    }

    @Test
    void list_passesExplicitDateBounds() {
        LocalDateTime from = LocalDateTime.of(2026, 12, 2, 0, 0);
        LocalDateTime to = LocalDateTime.of(2026, 12, 9, 23, 59, 59);
        when(appointmentRepository.findReminders(eq(ReminderStatus.PENDENTE), eq(from), eq(to)))
                .thenReturn(List.of());

        assertEquals(0, service.list("pendente", from, to).size());
        verify(appointmentRepository).findReminders(ReminderStatus.PENDENTE, from, to);
    }

    @Test
    void updateSchedule_setsRecipientAndAbsoluteSendTime() {
        Appointment appointment = appointment(LocalDateTime.of(2026, 12, 4, 15, 0));
        when(appointmentRepository.findById(appointment.getId())).thenReturn(Optional.of(appointment));

        Client other = new Client();
        other.setId(UUID.randomUUID());
        other.setName("Maria");
        other.setWhatsapp("11888888888");
        when(clientRepository.findById(other.getId())).thenReturn(Optional.of(other));

        LocalDateTime sendAt = LocalDateTime.of(2026, 12, 3, 10, 30);
        var response = service.updateSchedule(
                appointment.getId(),
                new br.com.esteticadeichmann.web.dto.AppointmentDtos.ReminderScheduleUpdateRequest(
                        other.getId(), sendAt));

        assertEquals(ReminderStatus.PENDENTE, appointment.getReminderStatus());
        assertEquals(sendAt, appointment.getReminderScheduledFor());
        assertEquals(true, appointment.isReminderManualSchedule());
        assertEquals(other.getId(), appointment.getReminderRecipient().getId());
        assertEquals("Maria", response.recipientClientName());
        assertEquals(sendAt, response.reminderScheduledFor());
        verify(appointmentRepository).save(appointment);
    }

    @Test
    void updateSchedule_rejectsSendAtOrAfterAppointment() {
        Appointment appointment = appointment(LocalDateTime.of(2026, 12, 4, 15, 0));
        when(appointmentRepository.findById(appointment.getId())).thenReturn(Optional.of(appointment));
        when(clientRepository.findById(appointment.getClient().getId()))
                .thenReturn(Optional.of(appointment.getClient()));

        try {
            service.updateSchedule(
                    appointment.getId(),
                    new br.com.esteticadeichmann.web.dto.AppointmentDtos.ReminderScheduleUpdateRequest(
                            appointment.getClient().getId(), LocalDateTime.of(2026, 12, 4, 15, 0)));
            throw new AssertionError("expected bad request");
        } catch (br.com.esteticadeichmann.web.ApiException ex) {
            assertEquals(400, ex.getStatus().value());
        }
    }

    @Test
    void reminderStatusLabel_na() {
        assertEquals("n/a", ReminderService.reminderStatusLabel(ReminderStatus.NA));
        assertEquals("pendente", ReminderService.reminderStatusLabel(ReminderStatus.PENDENTE));
    }

    private static ReminderSettings settings(int daysBefore, LocalTime sendTime) {
        ReminderSettings settings = new ReminderSettings();
        settings.setDaysBefore(daysBefore);
        settings.setSendTime(sendTime);
        return settings;
    }

    private static Appointment appointment(LocalDateTime startAt) {
        Appointment appointment = new Appointment();
        appointment.setId(UUID.randomUUID());
        appointment.setStartAt(startAt);
        appointment.setStatus(AppointmentStatus.AGENDADO);
        Client client = new Client();
        client.setId(UUID.randomUUID());
        client.setName("Aline");
        client.setWhatsapp("11999999999");
        appointment.setClient(client);
        Procedure procedure = new Procedure();
        procedure.setName("Limpeza");
        appointment.setProcedure(procedure);
        return appointment;
    }
}
