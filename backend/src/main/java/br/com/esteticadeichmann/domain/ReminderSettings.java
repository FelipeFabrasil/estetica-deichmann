package br.com.esteticadeichmann.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalTime;
import java.util.UUID;

/**
 * Singleton clinic policy for appointment WhatsApp reminders.
 * {@code daysBefore}=0 and {@code sendTime}=09:00 means “same day at 09:00”
 * (e.g. morning reminder for a 16:00 appointment). {@code daysBefore}=1 is the day before.
 */
@Entity
@Table(name = "reminder_settings")
public class ReminderSettings {

    public static final int DEFAULT_DAYS_BEFORE = 1;
    public static final LocalTime DEFAULT_SEND_TIME = LocalTime.of(9, 0);

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** 0 = same day as appointment; 1 = day before; … max 7. */
    @Column(nullable = false)
    private int daysBefore = DEFAULT_DAYS_BEFORE;

    @Column(nullable = false)
    private LocalTime sendTime = DEFAULT_SEND_TIME;

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public int getDaysBefore() {
        return daysBefore;
    }

    public void setDaysBefore(int daysBefore) {
        this.daysBefore = daysBefore;
    }

    public LocalTime getSendTime() {
        return sendTime;
    }

    public void setSendTime(LocalTime sendTime) {
        this.sendTime = sendTime;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
