package com.preppilot.candidate.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.DayOfWeek;
import java.util.UUID;

@Entity
@Table(name = "availability_rules")
public class AvailabilityRule {
    @Embeddable
    public record Id(@Column(name = "user_id") UUID userId, @Column(name = "weekday") int weekday) {}

    @EmbeddedId
    private Id id;

    @Column(name = "available_minutes", nullable = false)
    private int availableMinutes;

    protected AvailabilityRule() {}

    public AvailabilityRule(UUID userId, DayOfWeek day, int availableMinutes) {
        this.id = new Id(userId, day.getValue());
        this.availableMinutes = availableMinutes;
    }

    public DayOfWeek getDay() {
        return DayOfWeek.of(id.weekday());
    }

    public int getAvailableMinutes() {
        return availableMinutes;
    }
}
