package com.preppilot.candidate.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

@Entity
@Table(name = "candidate_profiles")
public class CandidateProfile {
    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "candidate_type", nullable = false)
    private CandidateType candidateType;

    @Column(name = "experience_years", nullable = false)
    private int experienceYears;

    @Column(name = "target_role", nullable = false)
    private String targetRole;

    @Column(name = "target_company")
    private String targetCompany;

    @Column(nullable = false)
    private String language;

    @Enumerated(EnumType.STRING)
    @Column(name = "self_rated_level", nullable = false)
    private SelfRatedLevel selfRatedLevel;

    @Column(name = "interviewed_before", nullable = false)
    private boolean interviewedBefore;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "target_date", nullable = false)
    private LocalDate targetDate;

    @Column(nullable = false)
    private String timezone;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "lock_version", nullable = false)
    private Long lockVersion;

    protected CandidateProfile() {}

    public CandidateProfile(UUID userId) {
        this.userId = userId;
    }

    public void update(ProfileDetails details, Instant now) {
        candidateType = details.candidateType();
        experienceYears = details.experienceYears();
        targetRole = details.targetRole();
        targetCompany = details.targetCompany();
        language = details.language();
        selfRatedLevel = details.selfRatedLevel();
        interviewedBefore = details.interviewedBefore();
        startDate = details.startDate();
        targetDate = details.targetDate();
        timezone = details.timezone().getId();
        updatedAt = now;
    }

    public ProfileDetails details() {
        return new ProfileDetails(candidateType, experienceYears, targetRole, targetCompany, language, selfRatedLevel,
                interviewedBefore, startDate, targetDate, ZoneId.of(timezone));
    }
}
