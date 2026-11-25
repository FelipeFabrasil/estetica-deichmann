package br.com.esteticadeichmann.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "owner_users")
public class OwnerUser {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /**
     * Login identifier. Nullable for Hibernate {@code ddl-auto: update} on existing
     * Postgres volumes that already have rows — seeder fills it on startup.
     */
    @Column(unique = true)
    private String username;

    /** Optional / secondary contact; login uses {@link #username}. */
    @Column(unique = true)
    private String email;

    /** Null until Carol defines her password via invite code (first access). */
    @Column
    private String passwordHash;

    /**
     * Nullable on purpose: Hibernate {@code ddl-auto: update} must be able to
     * {@code ADD COLUMN} on existing Postgres volumes that already have rows.
     * A {@code NOT NULL} column without DEFAULT fails with nulls on those rows
     * (crash after #23). Null means "legacy / not forced" — see {@link #needsPasswordSetup()}.
     */
    @Column
    private Boolean mustChangePassword;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public boolean isMustChangePassword() {
        return Boolean.TRUE.equals(mustChangePassword);
    }

    public void setMustChangePassword(boolean mustChangePassword) {
        this.mustChangePassword = mustChangePassword;
    }

    public boolean needsPasswordSetup() {
        if (passwordHash == null || passwordHash.isBlank()) {
            return true;
        }
        return Boolean.TRUE.equals(mustChangePassword);
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
