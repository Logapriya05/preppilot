package com.preppilot.catalog.domain;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "questions")
public class Question {
    @Id
    private String id;

    @Column(nullable = false)
    private String title;

    @Column(name = "normalized_title", nullable = false)
    private String normalizedTitle;

    @Column(nullable = false)
    private String statement;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Difficulty difficulty;

    @ElementCollection(fetch = FetchType.EAGER) // Every reader needs them; default_batch_fetch_size avoids N+1.
    @CollectionTable(name = "question_topic_tags", joinColumns = @JoinColumn(name = "question_id"))
    @OrderColumn(name = "position")
    @Column(name = "topic_id")
    private List<String> topicIds = new ArrayList<>();

    @Column(nullable = false)
    private String pattern;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private List<String> hints;

    @Column(name = "estimated_minutes", nullable = false)
    private int estimatedMinutes;

    @Column(name = "review_minutes", nullable = false)
    private int reviewMinutes;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false)
    private SourceType sourceType;

    @Column(name = "source_url")
    private String sourceUrl;

    @Column(nullable = false)
    private String attribution;

    @Column(nullable = false)
    private String licence;

    @Column(name = "verified_on", nullable = false)
    private LocalDate verifiedOn;

    @Column(name = "input_limits")
    private String inputLimits;

    @Column(name = "editorial_url")
    private String editorialUrl;

    @Column(name = "prerequisite_question_id")
    private String prerequisiteQuestionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Priority priority;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private QuestionStatus status;

    @Column(name = "content_version", nullable = false)
    private int contentVersion;

    @Column(name = "updated_by")
    private UUID updatedBy;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "lock_version", nullable = false)
    private Long lockVersion;

    protected Question() {}

    public Question(String id) {
        this.id = id;
        this.contentVersion = 0;
        this.status = QuestionStatus.DRAFT;
    }

    public void edit(QuestionContent content, UUID editor, Instant now) {
        title = content.title().strip();
        normalizedTitle = normalizeTitle(content.title());
        statement = content.statement().strip();
        difficulty = content.difficulty();
        if (!topicIds.equals(content.topicIds())) {
            topicIds = new ArrayList<>(content.topicIds());
        }
        pattern = content.pattern().strip();
        hints = List.copyOf(content.hints());
        estimatedMinutes = content.estimatedMinutes();
        reviewMinutes = content.reviewMinutes();
        sourceType = content.sourceType();
        sourceUrl = content.sourceUrl();
        attribution = content.attribution().strip();
        licence = content.licence().strip();
        verifiedOn = content.verifiedOn();
        inputLimits = content.inputLimits();
        editorialUrl = content.editorialUrl();
        prerequisiteQuestionId = content.prerequisiteQuestionId();
        priority = content.priority();
        contentVersion++;
        touch(editor, now);
    }

    public void moveTo(QuestionStatus newStatus, UUID editor, Instant now) {
        status = newStatus;
        touch(editor, now);
    }

    private void touch(UUID editor, Instant now) {
        updatedBy = editor;
        updatedAt = now;
    }

    /** "Two-Sum!" and "two sum" are the same title. The starter catalogue migration uses the same rule. */
    public static String normalizeTitle(String title) {
        return title.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").strip();
    }

    public String getId() {
        return id;
    }

    public QuestionContent content() {
        return new QuestionContent(title, statement, difficulty, List.copyOf(topicIds), pattern, List.copyOf(hints),
                estimatedMinutes, reviewMinutes, sourceType, sourceUrl, attribution, licence, verifiedOn,
                inputLimits, editorialUrl, prerequisiteQuestionId, priority);
    }

    public QuestionStatus getStatus() {
        return status;
    }

    public int getContentVersion() {
        return contentVersion;
    }
}
