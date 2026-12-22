package com.preppilot.performance.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** The estimate of one topic right after new evidence, kept for the trend. */
@Entity
@Immutable
@Table(name = "topic_mastery_snapshots")
public class MasterySnapshot {
    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "topic_id", nullable = false)
    private String topicId;

    @Column(nullable = false)
    private int score;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Confidence confidence;

    @Column(name = "sample_size", nullable = false)
    private int sampleSize;

    @Column(name = "model_version", nullable = false)
    private String modelVersion;

    @Column(name = "calculated_at", nullable = false)
    private Instant calculatedAt;

    protected MasterySnapshot() {}

    public MasterySnapshot(UUID userId, String topicId, MasteryModel.Estimate estimate, Instant now) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.topicId = topicId;
        this.score = estimate.score();
        this.confidence = estimate.confidence();
        this.sampleSize = estimate.sampleSize();
        this.modelVersion = MasteryModel.VERSION;
        this.calculatedAt = now;
    }

    public int getScore() {
        return score;
    }

    public Confidence getConfidence() {
        return confidence;
    }

    public int getSampleSize() {
        return sampleSize;
    }

    public Instant getCalculatedAt() {
        return calculatedAt;
    }
}
