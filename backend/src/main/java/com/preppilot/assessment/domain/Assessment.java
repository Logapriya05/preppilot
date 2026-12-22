package com.preppilot.assessment.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

/** A timed test. Once it is closed, nothing in it changes. */
@Entity
@Table(name = "assessments")
public class Assessment implements Persistable<UUID> {
    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "request_id", nullable = false)
    private UUID requestId;

    @Column(name = "task_id")
    private UUID taskId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AssessmentType type;

    @Column(name = "topic_id")
    private String topicId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AssessmentStatus status;

    @Column(name = "selection_version", nullable = false)
    private String selectionVersion;

    @Column(nullable = false)
    private int minutes;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "ends_at", nullable = false)
    private Instant endsAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    @OneToMany(cascade = CascadeType.PERSIST, fetch = FetchType.EAGER)
    @JoinColumn(name = "assessment_id", nullable = false, updatable = false)
    @OrderBy("position")
    private List<AssessmentItem> items = new ArrayList<>();

    @Transient
    private boolean isNew;

    protected Assessment() {}

    public Assessment(UUID id, UUID userId, UUID requestId, UUID taskId, AssessmentType type, String topicId,
            int minutes, List<String> questionIds, Instant now) {
        this.id = id;
        this.userId = userId;
        this.requestId = requestId;
        this.taskId = taskId;
        this.type = type;
        this.topicId = topicId;
        this.status = AssessmentStatus.OPEN;
        this.selectionVersion = TestSelection.VERSION;
        this.minutes = minutes;
        this.startedAt = now;
        this.endsAt = now.plus(Duration.ofMinutes(minutes));
        this.isNew = true;
        for (String question : questionIds) {
            items.add(new AssessmentItem(items.size() + 1, question));
        }
    }

    public void close(Instant now) {
        status = now.isAfter(endsAt) ? AssessmentStatus.EXPIRED : AssessmentStatus.SUBMITTED;
        closedAt = now.isAfter(endsAt) ? endsAt : now;
    }

    public Optional<AssessmentItem> item(int position) {
        return items.stream().filter(item -> item.getPosition() == position).findFirst();
    }

    public boolean isOpen() {
        return status == AssessmentStatus.OPEN;
    }

    @Override
    public UUID getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

    @PostLoad
    @PostPersist
    void saved() {
        isNew = false;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getTaskId() {
        return taskId;
    }

    public AssessmentType getType() {
        return type;
    }

    public String getTopicId() {
        return topicId;
    }

    public AssessmentStatus getStatus() {
        return status;
    }

    public int getMinutes() {
        return minutes;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getEndsAt() {
        return endsAt;
    }

    public Instant getClosedAt() {
        return closedAt;
    }

    public List<AssessmentItem> getItems() {
        return items;
    }
}
