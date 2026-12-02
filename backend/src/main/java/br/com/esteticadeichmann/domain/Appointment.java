package br.com.esteticadeichmann.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;
import org.hibernate.annotations.ColumnDefault;

@Entity
@Table(name = "appointments")
public class Appointment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "client_id")
    private Client client;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "procedure_id")
    private Procedure procedure;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "professional_id")
    private Professional professional;

    @Column(nullable = false)
    private LocalDateTime startAt;

    @Column(nullable = false)
    private LocalDateTime endAt;

    @Column(nullable = false)
    private Integer durationMinutes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AppointmentStatus status = AppointmentStatus.AGENDADO;

    @Column(length = 2000)
    private String observations;

    @Column(length = 2000)
    private String treatmentNotes;

    @Column(length = 2000)
    private String nextRecommendation;

    @Column(length = 500)
    private String cancelReason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReminderStatus reminderStatus = ReminderStatus.PENDENTE;

    private LocalDateTime reminderScheduledFor;

    private Instant reminderSentAt;

    @Column(length = 1000)
    private String reminderError;

    /**
     * Optional WhatsApp recipient override. When null, the appointment client receives the reminder.
     * Useful when the booked person differs from who should get the message.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reminder_recipient_client_id")
    private Client reminderRecipient;

    /**
     * When true, {@code reminderScheduledFor} was set explicitly on /lembretes and must not be
     * overwritten by the clinic-wide days-before policy.
     *
     * <p>Must ship a DB DEFAULT: Hibernate {@code ddl-auto: update} adds this column on existing
     * Postgres volumes; {@code NOT NULL} without DEFAULT fails when {@code appointments} already
     * has rows (prod 500 after #40 — column never created → every appointment SELECT breaks).
     */
    @Column(nullable = false)
    @ColumnDefault("false")
    private boolean reminderManualSchedule = false;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public Client getClient() {
        return client;
    }

    public void setClient(Client client) {
        this.client = client;
    }

    public Procedure getProcedure() {
        return procedure;
    }

    public void setProcedure(Procedure procedure) {
        this.procedure = procedure;
    }

    public Professional getProfessional() {
        return professional;
    }

    public void setProfessional(Professional professional) {
        this.professional = professional;
    }

    public LocalDateTime getStartAt() {
        return startAt;
    }

    public void setStartAt(LocalDateTime startAt) {
        this.startAt = startAt;
    }

    public LocalDateTime getEndAt() {
        return endAt;
    }

    public void setEndAt(LocalDateTime endAt) {
        this.endAt = endAt;
    }

    public Integer getDurationMinutes() {
        return durationMinutes;
    }

    public void setDurationMinutes(Integer durationMinutes) {
        this.durationMinutes = durationMinutes;
    }

    public AppointmentStatus getStatus() {
        return status;
    }

    public void setStatus(AppointmentStatus status) {
        this.status = status;
    }

    public String getObservations() {
        return observations;
    }

    public void setObservations(String observations) {
        this.observations = observations;
    }

    public String getTreatmentNotes() {
        return treatmentNotes;
    }

    public void setTreatmentNotes(String treatmentNotes) {
        this.treatmentNotes = treatmentNotes;
    }

    public String getNextRecommendation() {
        return nextRecommendation;
    }

    public void setNextRecommendation(String nextRecommendation) {
        this.nextRecommendation = nextRecommendation;
    }

    public String getCancelReason() {
        return cancelReason;
    }

    public void setCancelReason(String cancelReason) {
        this.cancelReason = cancelReason;
    }

    public ReminderStatus getReminderStatus() {
        return reminderStatus;
    }

    public void setReminderStatus(ReminderStatus reminderStatus) {
        this.reminderStatus = reminderStatus;
    }

    public LocalDateTime getReminderScheduledFor() {
        return reminderScheduledFor;
    }

    public void setReminderScheduledFor(LocalDateTime reminderScheduledFor) {
        this.reminderScheduledFor = reminderScheduledFor;
    }

    public Instant getReminderSentAt() {
        return reminderSentAt;
    }

    public void setReminderSentAt(Instant reminderSentAt) {
        this.reminderSentAt = reminderSentAt;
    }

    public String getReminderError() {
        return reminderError;
    }

    public void setReminderError(String reminderError) {
        this.reminderError = reminderError;
    }

    public Client getReminderRecipient() {
        return reminderRecipient;
    }

    public void setReminderRecipient(Client reminderRecipient) {
        this.reminderRecipient = reminderRecipient;
    }

    public boolean isReminderManualSchedule() {
        return reminderManualSchedule;
    }

    public void setReminderManualSchedule(boolean reminderManualSchedule) {
        this.reminderManualSchedule = reminderManualSchedule;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
