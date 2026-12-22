package com.preppilot.performance.application;

import com.preppilot.catalog.application.CatalogService;
import com.preppilot.catalog.domain.Question;
import com.preppilot.catalog.domain.QuestionContent;
import com.preppilot.performance.domain.MasteryModel;
import com.preppilot.performance.domain.MasteryModel.Estimate;
import com.preppilot.performance.domain.MasteryModel.Result;
import com.preppilot.performance.domain.MasteryModel.Review;
import com.preppilot.performance.domain.MasterySnapshot;
import com.preppilot.performance.domain.Outcome;
import com.preppilot.performance.domain.QuestionAttempt;
import com.preppilot.performance.infrastructure.MasterySnapshotRepository;
import com.preppilot.performance.infrastructure.QuestionAttemptRepository;
import com.preppilot.revision.application.RecallRecorded;
import com.preppilot.revision.application.RevisionService;
import com.preppilot.revision.domain.RevisionItem;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Works out topic estimates from attempts and reviews. A question counts toward every topic it is tagged with. */
@Service
@Transactional(readOnly = true)
public class MasteryService {
    private final QuestionAttemptRepository attempts;
    private final MasterySnapshotRepository snapshots;
    private final RevisionService revisions;
    private final CatalogService catalog;
    private final Clock clock;

    public MasteryService(QuestionAttemptRepository attempts, MasterySnapshotRepository snapshots,
            RevisionService revisions, CatalogService catalog, Clock clock) {
        this.attempts = attempts;
        this.snapshots = snapshots;
        this.revisions = revisions;
        this.catalog = catalog;
        this.clock = clock;
    }

    /** Current estimates by topic ID. Topics without evidence are missing. */
    public Map<String, Estimate> estimates(UUID userId) {
        Instant now = clock.instant();
        Map<String, QuestionAttempt> newest = new LinkedHashMap<>();
        for (QuestionAttempt attempt : attempts.findByUserIdOrderByAttemptedAtAscIdAsc(userId)) {
            if (attempt.getOutcome() != Outcome.ABANDONED) {
                newest.put(attempt.getQuestionId(), attempt);
            }
        }
        List<RevisionItem> reviews = revisions.done(userId);
        Set<String> ids = new HashSet<>(newest.keySet());
        reviews.forEach(item -> ids.add(item.getQuestionId()));
        Map<String, QuestionContent> questions = catalog.questionsById(ids).stream()
                .collect(Collectors.toMap(Question::getId, Question::content));

        Map<String, List<Result>> results = new TreeMap<>();
        newest.forEach((id, attempt) -> {
            QuestionContent question = questions.get(id);
            Result result = new Result(question.difficulty(), attempt.getOutcome(), attempt.getElapsedSeconds(),
                    question.estimatedMinutes(), days(attempt.getAttemptedAt(), now));
            question.topicIds().forEach(topic -> results.computeIfAbsent(topic, key -> new ArrayList<>()).add(result));
        });
        Map<String, List<Review>> recalls = new HashMap<>();
        for (RevisionItem item : reviews) {
            Review review = new Review(item.getResult(), days(item.getClosedAt(), now));
            questions.get(item.getQuestionId()).topicIds()
                    .forEach(topic -> recalls.computeIfAbsent(topic, key -> new ArrayList<>()).add(review));
        }
        Map<String, Estimate> estimates = new TreeMap<>();
        results.forEach((topic, list) -> MasteryModel.estimate(list, recalls.getOrDefault(topic, List.of()))
                .ifPresent(estimate -> estimates.put(topic, estimate)));
        return estimates;
    }

    public List<MasterySnapshot> history(UUID userId, String topicId) {
        return snapshots.findByUserIdAndTopicIdOrderByCalculatedAtAsc(userId, topicId);
    }

    /** Runs inside the transaction that recorded the review. */
    @EventListener
    @Transactional
    public void onRecall(RecallRecorded event) {
        recalculate(event.userId(), event.questionId());
    }

    /** Saves a snapshot of each topic that new evidence about this question touches. */
    @Transactional
    public void recalculate(UUID userId, String questionId) {
        Map<String, Estimate> estimates = estimates(userId);
        for (String topic : catalog.publishedQuestion(questionId).content().topicIds()) {
            if (estimates.containsKey(topic)) {
                snapshots.save(new MasterySnapshot(userId, topic, estimates.get(topic), clock.instant()));
            }
        }
    }

    private static double days(Instant from, Instant to) {
        return Duration.between(from, to).toSeconds() / 86_400.0;
    }
}
