package br.com.esteticadeichmann.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "client_packages")
public class ClientPackage {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    private Client client;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "package_template_id", nullable = false)
    private PackageTemplate packageTemplate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ClientPackageStatus status = ClientPackageStatus.ACTIVE;

    @Column(nullable = false)
    private LocalDate startedAt;

    private LocalDateTime pausedAt;

    @Column(nullable = false)
    private Integer sessionsTotal;

    @Column(nullable = false)
    private Integer sessionsUsed = 0;

    @Column(length = 2000)
    private String notes;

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

    public PackageTemplate getPackageTemplate() {
        return packageTemplate;
    }

    public void setPackageTemplate(PackageTemplate packageTemplate) {
        this.packageTemplate = packageTemplate;
    }

    public ClientPackageStatus getStatus() {
        return status;
    }

    public void setStatus(ClientPackageStatus status) {
        this.status = status;
    }

    public LocalDate getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(LocalDate startedAt) {
        this.startedAt = startedAt;
    }

    public LocalDateTime getPausedAt() {
        return pausedAt;
    }

    public void setPausedAt(LocalDateTime pausedAt) {
        this.pausedAt = pausedAt;
    }

    public Integer getSessionsTotal() {
        return sessionsTotal;
    }

    public void setSessionsTotal(Integer sessionsTotal) {
        this.sessionsTotal = sessionsTotal;
    }

    public Integer getSessionsUsed() {
        return sessionsUsed;
    }

    public void setSessionsUsed(Integer sessionsUsed) {
        this.sessionsUsed = sessionsUsed;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
