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
    private EvolutionWhatsAppClient whatsAppClient;
    private Clock clock;
    private ReminderService service;

    @BeforeEach
    void setUp() {
        appointmentRepository = mock(AppointmentRepository.class);
        reminderSettingsRepository = mock(ReminderSettingsRepository.class);
        whatsAppClient = mock(EvolutionWhatsAppClient.class);
        // 2026-12-02 12:21 America/Sao_Paulo — Felipe's report window
        clock = Clock.fixed(Instant.parse("2026-12-02T15:21:00Z"), ZONE);
        service = new ReminderService(
                appointmentRepository, reminderSettingsRepository, whatsAppClient, clock);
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
        client.setName("Aline");
        client.setWhatsapp("11999999999");
        appointment.setClient(client);
        Procedure procedure = new Procedure();
        procedure.setName("Limpeza");
        appointment.setProcedure(procedure);
        return appointment;
    }
}
