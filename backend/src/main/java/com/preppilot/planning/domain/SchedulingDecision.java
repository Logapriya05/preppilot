package com.preppilot.planning.domain;

import com.preppilot.scheduler.model.ReasonCode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "scheduling_decisions")
public class SchedulingDecision implements Persistable<UUID> {
    @Id
    @Column(name = "task_id")
    private UUID taskId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "reason_codes", nullable = false)
    private List<ReasonCode> reasonCodes;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "score_components", nullable = false)
    private Map<String, Double> scoreComponents;

    /** Tells Spring Data to insert without looking the row up first. */
    @Transient
    private boolean isNew = true;

    protected SchedulingDecision() {}

    public SchedulingDecision(UUID taskId, List<ReasonCode> reasonCodes, Map<String, Double> scoreComponents) {
        this.taskId = taskId;
        this.reasonCodes = reasonCodes;
        this.scoreComponents = scoreComponents;
    }

    @PostLoad
    @PostPersist
    void markStored() {
        isNew = false;
    }

    @Override
    public UUID getId() {
        return taskId;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

    public List<ReasonCode> getReasonCodes() {
        return reasonCodes;
    }

    public Map<String, Double> getScoreComponents() {
        return scoreComponents;
    }
}
