package com.preppilot.candidate.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.UUID;

/** Replaces the weekly rule on one date. Zero minutes means a day off. */
@Entity
@Table(name = "availability_exceptions")
public class AvailabilityException {
    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(nullable = false)
    private LocalDate date;

    @Column(name = "available_minutes", nullable = false)
    private int availableMinutes;

    private String reason;

    protected AvailabilityException() {}

    public AvailabilityException(UUID userId, LocalDate date, int availableMinutes, String reason) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.date = date;
        this.availableMinutes = availableMinutes;
        this.reason = reason;
    }

    public UUID getId() {
        return id;
    }

    public LocalDate getDate() {
        return date;
    }

    public int getAvailableMinutes() {
        return availableMinutes;
    }

    public String getReason() {
        return reason;
    }
}
