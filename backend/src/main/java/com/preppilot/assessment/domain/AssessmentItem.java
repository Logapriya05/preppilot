package com.preppilot.assessment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "assessment_items")
public class AssessmentItem {
    @Id
    private UUID id;

    @Column(nullable = false)
    private int position;

    @Column(name = "question_id", nullable = false)
    private String questionId;

    /** Null until answered. */
    private Boolean solved;

    @Column(name = "elapsed_seconds")
    private Integer elapsedSeconds;

    protected AssessmentItem() {}

    AssessmentItem(int position, String questionId) {
        this.id = UUID.randomUUID();
        this.position = position;
        this.questionId = questionId;
    }

    public void answer(boolean solved, int elapsedSeconds) {
        this.solved = solved;
        this.elapsedSeconds = elapsedSeconds;
    }

    public UUID getId() {
        return id;
    }

    public int getPosition() {
        return position;
    }

    public String getQuestionId() {
        return questionId;
    }

    public Boolean getSolved() {
        return solved;
    }

    public Integer getElapsedSeconds() {
        return elapsedSeconds;
    }
}
