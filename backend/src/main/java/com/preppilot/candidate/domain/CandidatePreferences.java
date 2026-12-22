package com.preppilot.candidate.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "candidate_preferences")
public class CandidatePreferences {
    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "difficulty_policy", nullable = false)
    private DifficultyPolicy difficultyPolicy;

    @Enumerated(EnumType.STRING)
    @Column(name = "revision_policy", nullable = false)
    private RevisionPolicy revisionPolicy;

    @Column(name = "include_assessments", nullable = false)
    private boolean includeAssessments;

    @Column(name = "daily_question_target", nullable = false)
    private int dailyQuestionTarget;

    @Column(name = "max_hard_per_day", nullable = false)
    private int maxHardPerDay;

    @Column(name = "break_minutes_per_hour", nullable = false)
    private int breakMinutesPerHour;

    @Column(name = "policy_version", nullable = false)
    private String policyVersion;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "lock_version", nullable = false)
    private Long lockVersion;

    protected CandidatePreferences() {}

    public CandidatePreferences(UUID userId) {
        this.userId = userId;
    }

    public void update(PreferenceDetails details, Instant now) {
        difficultyPolicy = details.difficultyPolicy();
        revisionPolicy = details.revisionPolicy();
        includeAssessments = details.includeAssessments();
        dailyQuestionTarget = details.dailyQuestionTarget();
        maxHardPerDay = details.maxHardPerDay();
        breakMinutesPerHour = details.breakMinutesPerHour();
        policyVersion = PreferenceDetails.POLICY_VERSION;
        updatedAt = now;
    }

    public PreferenceDetails details() {
        return new PreferenceDetails(
                difficultyPolicy, revisionPolicy, includeAssessments, dailyQuestionTarget, maxHardPerDay,
                breakMinutesPerHour);
    }
}
