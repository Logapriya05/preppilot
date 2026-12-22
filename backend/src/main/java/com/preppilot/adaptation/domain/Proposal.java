package com.preppilot.adaptation.domain;

import com.preppilot.planning.domain.PlanSnapshot;
import com.preppilot.planning.domain.PlanVersion;
import com.preppilot.planning.domain.Trigger;
import com.preppilot.scheduler.model.Feasibility;
import com.preppilot.scheduler.model.Finding;
import com.preppilot.scheduler.model.Schedule;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** A proposed plan update. It keeps the input, not the schedule, because the same input gives the same schedule. */
@Entity
@Table(name = "rescheduling_events")
public class Proposal {
    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "plan_id", nullable = false)
    private UUID planId;

    @Column(name = "source_version_id", nullable = false)
    private UUID sourceVersionId;

    @Column(name = "result_version_id")
    private UUID resultVersionId;

    @Column(name = "request_id", nullable = false)
    private UUID requestId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Trigger trigger;

    @Column(name = "algorithm_version", nullable = false)
    private String algorithmVersion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ProposalStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Feasibility feasibility;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "input_snapshot", nullable = false)
    private PlanSnapshot inputSnapshot;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private List<Finding> findings;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private Summary summary;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private List<Change> changes;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "decided_at")
    private Instant decidedAt;

    @Version
    @Column(name = "lock_version", nullable = false)
    private Long lockVersion;

    protected Proposal() {}

    public Proposal(UUID userId, UUID requestId, PlanVersion source, Trigger trigger, PlanSnapshot snapshot,
            Schedule schedule, Summary summary, List<Change> changes, Instant now) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.planId = source.getPlanId();
        this.sourceVersionId = source.getId();
        this.requestId = requestId;
        this.trigger = trigger;
        this.algorithmVersion = schedule.algorithmVersion();
        this.status = ProposalStatus.PROPOSED;
        this.feasibility = schedule.feasibility();
        this.inputSnapshot = snapshot;
        this.findings = schedule.findings();
        this.summary = summary;
        this.changes = changes;
        this.createdAt = now;
    }

    public void accept(UUID versionId, Instant now) {
        status = ProposalStatus.ACCEPTED;
        resultVersionId = versionId;
        decidedAt = now;
    }

    public void reject(Instant now) {
        status = ProposalStatus.REJECTED;
        decidedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public UUID getSourceVersionId() {
        return sourceVersionId;
    }

    public UUID getResultVersionId() {
        return resultVersionId;
    }

    public Trigger getTrigger() {
        return trigger;
    }

    public String getAlgorithmVersion() {
        return algorithmVersion;
    }

    public ProposalStatus getStatus() {
        return status;
    }

    public Feasibility getFeasibility() {
        return feasibility;
    }

    public PlanSnapshot getInputSnapshot() {
        return inputSnapshot;
    }

    public List<Finding> getFindings() {
        return findings;
    }

    public Summary getSummary() {
        return summary;
    }

    public List<Change> getChanges() {
        return changes;
    }

    public Instant getDecidedAt() {
        return decidedAt;
    }
}
