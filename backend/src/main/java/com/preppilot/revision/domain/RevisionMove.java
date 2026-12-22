package com.preppilot.revision.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** A record that the candidate moved a review, and why. */
@Entity
@Immutable
@Table(name = "revision_moves")
public class RevisionMove {
    @Id
    private UUID id;

    @Column(name = "item_id", nullable = false)
    private UUID itemId;

    @Column(name = "from_day", nullable = false)
    private LocalDate fromDay;

    @Column(name = "to_day", nullable = false)
    private LocalDate toDay;

    @Column(nullable = false)
    private String reason;

    @Column(name = "moved_at", nullable = false)
    private Instant movedAt;

    protected RevisionMove() {}

    public RevisionMove(RevisionItem item, LocalDate toDay, String reason, Instant now) {
        this.id = UUID.randomUUID();
        this.itemId = item.getId();
        this.fromDay = item.getDueOn();
        this.toDay = toDay;
        this.reason = reason;
        this.movedAt = now;
    }
}
