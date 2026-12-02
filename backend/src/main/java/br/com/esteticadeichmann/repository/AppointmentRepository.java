package br.com.esteticadeichmann.repository;

import br.com.esteticadeichmann.domain.Appointment;
import br.com.esteticadeichmann.domain.AppointmentStatus;
import br.com.esteticadeichmann.domain.ReminderStatus;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AppointmentRepository extends JpaRepository<Appointment, UUID> {

    @Query("""
            SELECT a FROM Appointment a
            JOIN FETCH a.client
            JOIN FETCH a.procedure
            JOIN FETCH a.professional
            WHERE a.id = :id
            """)
    java.util.Optional<Appointment> findDetailedById(@Param("id") UUID id);

    @Query("""
            SELECT a FROM Appointment a
            JOIN FETCH a.client
            JOIN FETCH a.procedure
            JOIN FETCH a.professional
            WHERE a.professional.id = :professionalId
              AND a.startAt < :rangeEnd
              AND a.endAt > :rangeStart
              AND a.status NOT IN :excluded
            ORDER BY a.startAt ASC
            """)
    List<Appointment> findInRange(
            @Param("professionalId") UUID professionalId,
            @Param("rangeStart") LocalDateTime rangeStart,
            @Param("rangeEnd") LocalDateTime rangeEnd,
            @Param("excluded") List<AppointmentStatus> excluded);

    @Query("""
            SELECT COUNT(a) > 0 FROM Appointment a
            WHERE a.professional.id = :professionalId
              AND a.status NOT IN :excluded
              AND a.startAt < :endAt
              AND a.endAt > :startAt
              AND (:excludeId IS NULL OR a.id <> :excludeId)
            """)
    boolean hasConflict(
            @Param("professionalId") UUID professionalId,
            @Param("startAt") LocalDateTime startAt,
            @Param("endAt") LocalDateTime endAt,
            @Param("excludeId") UUID excludeId,
            @Param("excluded") List<AppointmentStatus> excluded);

    @Query("""
            SELECT a FROM Appointment a
            JOIN FETCH a.client
            JOIN FETCH a.procedure
            JOIN FETCH a.professional
            WHERE a.client.id = :clientId
            ORDER BY a.startAt DESC
            """)
    List<Appointment> findByClientIdOrderByStartAtDesc(@Param("clientId") UUID clientId);

    /**
     * {@code from}/{@code to} must be non-null. PostgreSQL cannot infer JDBC types for
     * {@code (:from IS NULL OR ...)} bindings (Hibernate expands each named param twice),
     * which caused production 500s on GET /api/reminders after the lembretes queue UI
     * started calling this query on every load.
     */
    @Query("""
            SELECT a FROM Appointment a
            JOIN FETCH a.client
            JOIN FETCH a.procedure
            JOIN FETCH a.professional
            LEFT JOIN FETCH a.reminderRecipient
            WHERE a.reminderStatus = :status
              AND a.startAt >= :from
              AND a.startAt <= :to
            ORDER BY a.reminderScheduledFor ASC NULLS LAST, a.startAt ASC
            """)
    List<Appointment> findReminders(
            @Param("status") ReminderStatus status,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);

    @Query("""
            SELECT COUNT(a) FROM Appointment a
            WHERE a.reminderStatus = br.com.esteticadeichmann.domain.ReminderStatus.FALHOU
              AND a.startAt > :now
              AND a.status NOT IN :excluded
            """)
    long countFailedFutureReminders(
            @Param("now") LocalDateTime now,
            @Param("excluded") List<AppointmentStatus> excluded);

    @Query("""
            SELECT a FROM Appointment a
            JOIN FETCH a.client
            JOIN FETCH a.procedure
            LEFT JOIN FETCH a.reminderRecipient
            WHERE a.reminderStatus = br.com.esteticadeichmann.domain.ReminderStatus.PENDENTE
              AND a.reminderScheduledFor IS NOT NULL
              AND a.reminderScheduledFor <= :now
              AND a.startAt > :now
              AND a.status NOT IN :excluded
            """)
    List<Appointment> findDueReminders(
            @Param("now") LocalDateTime now,
            @Param("excluded") List<AppointmentStatus> excluded);

    @Query("""
            SELECT a FROM Appointment a
            WHERE a.startAt > :now
              AND a.status NOT IN :excluded
              AND a.reminderStatus IN :statuses
              AND a.reminderManualSchedule = false
            """)
    List<Appointment> findForReminderReschedule(
            @Param("now") LocalDateTime now,
            @Param("excluded") List<AppointmentStatus> excluded,
            @Param("statuses") List<ReminderStatus> statuses);

    @Query("""
            SELECT a FROM Appointment a
            JOIN FETCH a.client
            JOIN FETCH a.procedure
            JOIN FETCH a.professional
            LEFT JOIN FETCH a.reminderRecipient
            WHERE a.client.id = :clientId
              AND a.startAt > :now
              AND a.status NOT IN :excluded
            ORDER BY a.startAt ASC
            """)
    List<Appointment> findUpcomingByClient(
            @Param("clientId") UUID clientId,
            @Param("now") LocalDateTime now,
            @Param("excluded") List<AppointmentStatus> excluded);

    long countByProcedureId(UUID procedureId);
}
