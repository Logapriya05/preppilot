package com.preppilot.planning.domain;

import com.preppilot.scheduler.model.PlannedTask;
import com.preppilot.scheduler.model.TaskType;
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

@Entity
@Table(name = "scheduled_tasks")
public class ScheduledTask {
    @Id
    private UUID id;

    @Column(name = "plan_version_id", nullable = false)
    private UUID planVersionId;

    @Column(nullable = false)
    private LocalDate date;

    @Column(nullable = false)
    private int sequence;

    @Enumerated(EnumType.STRING)
    @Column(name = "task_type", nullable = false)
    private TaskType type;

    @Column(name = "topic_id")
    private String topicId;

    @Column(name = "question_id")
    private String questionId;

    @Column(name = "estimated_minutes", nullable = false)
    private int estimatedMinutes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TaskStatus status;

    @Column(name = "completed_at")
    private Instant completedAt;

    /** Null unless the task was skipped with a reason. */
    @Enumerated(EnumType.STRING)
    @Column(name = "skip_reason")
    private SkipReason skipReason;

    @Column(nullable = false)
    private boolean pinned;

    @Version
    @Column(name = "lock_version", nullable = false)
    private Long lockVersion;

    protected ScheduledTask() {}

    /** @param before how many tasks of the same day come first */
    public ScheduledTask(UUID planVersionId, PlannedTask planned, int before) {
        this.id = UUID.randomUUID();
        this.planVersionId = planVersionId;
        this.date = planned.date();
        this.sequence = before + planned.sequence();
        this.type = planned.type();
        this.topicId = planned.topicId();
        this.questionId = planned.questionId();
        this.estimatedMinutes = planned.minutes();
        this.status = TaskStatus.PENDING;
        this.pinned = planned.pinned();
    }

    /** Carries a closed task into a newer version of the plan, unchanged. */
    public ScheduledTask copyInto(UUID newVersionId) {
        ScheduledTask copy = new ScheduledTask();
        copy.id = UUID.randomUUID();
        copy.planVersionId = newVersionId;
        copy.date = date;
        copy.sequence = sequence;
        copy.type = type;
        copy.topicId = topicId;
        copy.questionId = questionId;
        copy.estimatedMinutes = estimatedMinutes;
        copy.status = status;
        copy.completedAt = completedAt;
        copy.skipReason = skipReason;
        copy.pinned = pinned;
        return copy;
    }

    public void moveTo(TaskStatus newStatus, Instant now) {
        if (newStatus != status) {
            status = newStatus;
            completedAt = newStatus == TaskStatus.DONE ? now : null;
            skipReason = null;
        }
    }

    public void setSkipReason(SkipReason skipReason) {
        this.skipReason = skipReason;
    }

    public SkipReason getSkipReason() {
        return skipReason;
    }

    public void setPinned(boolean pinned) {
        this.pinned = pinned;
    }

    public UUID getId() {
        return id;
    }

    public UUID getPlanVersionId() {
        return planVersionId;
    }

    public LocalDate getDate() {
        return date;
    }

    public int getSequence() {
        return sequence;
    }

    public TaskType getType() {
        return type;
    }

    public String getTopicId() {
        return topicId;
    }

    public String getQuestionId() {
        return questionId;
    }

    public int getEstimatedMinutes() {
        return estimatedMinutes;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public boolean isPinned() {
        return pinned;
    }
}
