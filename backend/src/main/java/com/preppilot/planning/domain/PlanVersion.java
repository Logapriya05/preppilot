package com.preppilot.planning.domain;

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
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** One schedule of a plan. After it is replaced it never changes. */
@Entity
@Table(name = "plan_versions")
public class PlanVersion {
    @Id
    private UUID id;

    @Column(name = "plan_id", nullable = false)
    private UUID planId;

    @Column(name = "version_number", nullable = false)
    private int versionNumber;

    @Column(name = "source_version_id")
    private UUID sourceVersionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Trigger trigger;

    @Column(name = "algorithm_version", nullable = false)
    private String algorithmVersion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Feasibility feasibility;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private VersionStatus status;

    @Column(name = "starts_on", nullable = false)
    private LocalDate startsOn;

    @Column(name = "ends_on", nullable = false)
    private LocalDate endsOn;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "input_snapshot", nullable = false)
    private PlanSnapshot inputSnapshot;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private List<Finding> findings;

    @Column(name = "available_minutes", nullable = false)
    private long availableMinutes;

    @Column(name = "required_minutes", nullable = false)
    private long requiredMinutes;

    @Column(name = "planned_minutes", nullable = false)
    private long plannedMinutes;

    @Column(name = "created_by", nullable = false)
    private UUID createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Version
    @Column(name = "lock_version", nullable = false)
    private Long lockVersion;

    protected PlanVersion() {}

    public PlanVersion(Plan plan, PlanVersion source, Trigger trigger, PlanSnapshot snapshot, Schedule schedule,
            LocalDate startsOn, UUID createdBy, Instant now) {
        this.id = UUID.randomUUID();
        this.planId = plan.getId();
        this.versionNumber = source == null ? 1 : source.versionNumber + 1;
        this.sourceVersionId = source == null ? null : source.id;
        this.trigger = trigger;
        this.algorithmVersion = schedule.algorithmVersion();
        this.feasibility = schedule.feasibility();
        this.status = VersionStatus.ACTIVE;
        this.startsOn = startsOn;
        this.endsOn = snapshot.input().to();
        this.inputSnapshot = snapshot;
        this.findings = schedule.findings();
        this.availableMinutes = schedule.availableMinutes();
        this.requiredMinutes = schedule.requiredMinutes();
        this.plannedMinutes = schedule.plannedMinutes();
        this.createdBy = createdBy;
        this.createdAt = now;
    }

    public void supersede() {
        status = VersionStatus.SUPERSEDED;
    }

    public UUID getId() {
        return id;
    }

    public UUID getPlanId() {
        return planId;
    }

    public int getVersionNumber() {
        return versionNumber;
    }

    public Trigger getTrigger() {
        return trigger;
    }

    public String getAlgorithmVersion() {
        return algorithmVersion;
    }

    public Feasibility getFeasibility() {
        return feasibility;
    }

    public VersionStatus getStatus() {
        return status;
    }

    public LocalDate getStartsOn() {
        return startsOn;
    }

    public LocalDate getEndsOn() {
        return endsOn;
    }

    public PlanSnapshot getInputSnapshot() {
        return inputSnapshot;
    }

    public List<Finding> getFindings() {
        return findings;
    }

    public long getAvailableMinutes() {
        return availableMinutes;
    }

    public long getPlannedMinutes() {
        return plannedMinutes;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
