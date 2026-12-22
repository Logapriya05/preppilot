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

/** One try at a question. It never changes after it is saved. */
@Entity
@Immutable
@Table(name = "question_attempts")
public class QuestionAttempt {
    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "question_id", nullable = false)
    private String questionId;

    @Column(name = "task_id")
    private UUID taskId;

    /** Null outside a timed test. */
    @Column(name = "assessment_id")
    private UUID assessmentId;

    @Column(name = "request_id", nullable = false)
    private UUID requestId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Outcome outcome;

    @Column(name = "elapsed_seconds")
    private Integer elapsedSeconds;

    @Column(name = "hints_used", nullable = false)
    private int hintsUsed;

    private Integer confidence;

    private String language;

    @Enumerated(EnumType.STRING)
    private Mistake mistake;

    private String note;

    /** When the candidate opened or started it, if known. */
    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "solution_seen", nullable = false)
    private boolean solutionSeen;

    @Column(name = "attempted_at", nullable = false)
    private Instant attemptedAt;

    protected QuestionAttempt() {}

    public QuestionAttempt(UUID userId, String questionId, UUID taskId, UUID assessmentId, UUID requestId,
            String language, AttemptDetails details, Instant now) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.questionId = questionId;
        this.taskId = taskId;
        this.assessmentId = assessmentId;
        this.requestId = requestId;
        this.language = language;
        this.outcome = details.outcome();
        this.elapsedSeconds = details.elapsedSeconds();
        this.hintsUsed = details.hintsUsed();
        this.confidence = details.confidence();
        this.mistake = details.mistake();
        this.note = details.note();
        // A device clock that runs ahead must not make an attempt start after its end.
        this.startedAt = details.startedAt() != null && details.startedAt().isAfter(now) ? now : details.startedAt();
        this.solutionSeen = details.solutionSeen();
        this.attemptedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public String getQuestionId() {
        return questionId;
    }

    public UUID getTaskId() {
        return taskId;
    }

    public UUID getAssessmentId() {
        return assessmentId;
    }

    public Outcome getOutcome() {
        return outcome;
    }

    public Integer getElapsedSeconds() {
        return elapsedSeconds;
    }

    public int getHintsUsed() {
        return hintsUsed;
    }

    public Integer getConfidence() {
        return confidence;
    }

    public String getLanguage() {
        return language;
    }

    public Mistake getMistake() {
        return mistake;
    }

    public String getNote() {
        return note;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public boolean isSolutionSeen() {
        return solutionSeen;
    }

    public Instant getAttemptedAt() {
        return attemptedAt;
    }
}
