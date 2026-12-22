package com.preppilot.revision.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** One planned review of a question. */
@Entity
@Table(name = "revision_items")
public class RevisionItem {
    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "question_id", nullable = false)
    private String questionId;

    @Column(name = "source_attempt_id", nullable = false)
    private UUID sourceAttemptId;

    @Column(name = "due_on", nullable = false)
    private LocalDate dueOn;

    @Column(name = "interval_days", nullable = false)
    private int intervalDays;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RevisionStatus status;

    @Enumerated(EnumType.STRING)
    private Recall result;

    @Column(name = "policy_version", nullable = false)
    private String policyVersion;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    @Version
    @Column(name = "lock_version", nullable = false)
    private Long lockVersion;

    protected RevisionItem() {}

    public RevisionItem(UUID userId, String questionId, UUID sourceAttemptId, LocalDate today, int intervalDays,
            Instant now) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.questionId = questionId;
        this.sourceAttemptId = sourceAttemptId;
        this.dueOn = today.plusDays(intervalDays);
        this.intervalDays = intervalDays;
        this.status = RevisionStatus.ACTIVE;
        this.policyVersion = Spacing.VERSION;
        this.createdAt = now;
    }

    /** Closes this review and returns the next one in the chain. */
    public RevisionItem complete(Recall recall, LocalDate today, Instant now) {
        status = RevisionStatus.DONE;
        result = recall;
        closedAt = now;
        return new RevisionItem(userId, questionId, sourceAttemptId, today, Spacing.next(intervalDays, recall), now);
    }

    public void replace(Instant now) {
        status = RevisionStatus.REPLACED;
        closedAt = now;
    }

    public void moveTo(LocalDate day) {
        dueOn = day;
    }

    public UUID getId() {
        return id;
    }

    public String getQuestionId() {
        return questionId;
    }

    public LocalDate getDueOn() {
        return dueOn;
    }

    public int getIntervalDays() {
        return intervalDays;
    }

    public RevisionStatus getStatus() {
        return status;
    }

    public Recall getResult() {
        return result;
    }

    public Instant getClosedAt() {
        return closedAt;
    }
}
