package com.preppilot.ai.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

/** What one call cost and how it ended. It holds none of the text. */
@Entity
@Table(name = "ai_usage_records")
public class AiUsage implements Persistable<UUID> {
    public enum Status { ANSWERED, REFUSED, INVALID, FAILED }

    @Id
    private UUID id;

    @Column(name = "user_id")
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AiFeature feature;

    @Column(name = "prompt_version", nullable = false)
    private String promptVersion;

    @Column(nullable = false)
    private String provider;

    @Column(nullable = false)
    private String model;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status;

    @Column(name = "input_tokens", nullable = false)
    private int inputTokens;

    @Column(name = "output_tokens", nullable = false)
    private int outputTokens;

    @Column(name = "estimated_cost_micros", nullable = false)
    private long estimatedCostMicros;

    @Column(name = "latency_ms", nullable = false)
    private int latencyMs;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected AiUsage() {}

    public AiUsage(UUID userId, AiFeature feature, String provider, String model, Status status, int inputTokens,
            int outputTokens, long estimatedCostMicros, int latencyMs, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.feature = feature;
        this.promptVersion = feature.promptVersion();
        this.provider = provider;
        this.model = model;
        this.status = status;
        this.inputTokens = inputTokens;
        this.outputTokens = outputTokens;
        this.estimatedCostMicros = estimatedCostMicros;
        this.latencyMs = latencyMs;
        this.createdAt = createdAt;
    }

    @Override
    public UUID getId() {
        return id;
    }

    /** Records are only ever added. */
    @Override
    public boolean isNew() {
        return true;
    }
}
