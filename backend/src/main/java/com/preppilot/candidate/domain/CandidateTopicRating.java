package com.preppilot.candidate.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "candidate_topic_ratings")
public class CandidateTopicRating {
    @Embeddable
    public record Id(@Column(name = "user_id") UUID userId, @Column(name = "topic_id") String topicId) {}

    @EmbeddedId
    private Id id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TopicRating rating;

    protected CandidateTopicRating() {}

    public CandidateTopicRating(UUID userId, String topicId, TopicRating rating) {
        this.id = new Id(userId, topicId);
        this.rating = rating;
    }

    public String getTopicId() {
        return id.topicId();
    }

    public TopicRating getRating() {
        return rating;
    }
}
