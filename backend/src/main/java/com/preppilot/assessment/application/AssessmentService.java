package com.preppilot.assessment.application;

import com.preppilot.assessment.domain.Assessment;
import com.preppilot.assessment.domain.AssessmentItem;
import com.preppilot.assessment.domain.AssessmentStatus;
import com.preppilot.assessment.domain.AssessmentType;
import com.preppilot.assessment.domain.TestSelection;
import com.preppilot.assessment.domain.TestSelection.Candidate;
import com.preppilot.assessment.infrastructure.AssessmentRepository;
import com.preppilot.catalog.application.CatalogService;
import com.preppilot.catalog.domain.Priority;
import com.preppilot.catalog.domain.Question;
import com.preppilot.performance.application.AttemptService;
import com.preppilot.performance.domain.AttemptDetails;
import com.preppilot.performance.domain.Outcome;
import com.preppilot.performance.domain.QuestionAttempt;
import com.preppilot.planning.application.PlanService;
import com.preppilot.scheduler.model.TaskType;
import com.preppilot.shared.error.ApiException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Runs timed tests. The server keeps the time. A test whose time is up is closed by the next request that touches it,
 * and closing turns its answers into attempts, so they count like any other result.
 */
@Service
@Transactional
public class AssessmentService {
    /** Lets an answer given in the last second still arrive. */
    private static final Duration GRACE = Duration.ofSeconds(30);

    private final AssessmentRepository tests;
    private final CatalogService catalog;
    private final AttemptService attempts;
    private final PlanService plans;
    private final Clock clock;

    public AssessmentService(AssessmentRepository tests, CatalogService catalog, AttemptService attempts,
            PlanService plans, Clock clock) {
        this.tests = tests;
        this.catalog = catalog;
        this.attempts = attempts;
        this.plans = plans;
        this.clock = clock;
    }

    /** Without a topic the test covers the topics with results, or every topic while there are none. */
    public Assessment start(UUID userId, UUID requestId, String topicId, int minutes, UUID taskId) {
        Optional<Assessment> earlier = tests.findByUserIdAndRequestId(userId, requestId);
        if (earlier.isPresent()) {
            return earlier.get();
        }
        Optional<Assessment> open = tests.findByUserIdAndStatus(userId, AssessmentStatus.OPEN)
                .map(test -> find(userId, test.getId())).filter(Assessment::isOpen);
        if (open.isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "TEST_OPEN", "Finish the test you started first.");
        }
        if (taskId != null && plans.requireEditable(userId, taskId).getType() != TaskType.ASSESSMENT) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "NOT_A_TEST", "That task is not a test.");
        }
        Instant now = clock.instant();
        Map<String, Double> triedDaysAgo = new HashMap<>();
        for (QuestionAttempt attempt : attempts.all(userId)) {
            triedDaysAgo.put(attempt.getQuestionId(),
                    Duration.between(attempt.getAttemptedAt(), now).toSeconds() / 86_400.0);
        }
        List<Question> questions = catalog.activeQuestions(Priority.MUST);
        Set<String> topics = new HashSet<>();
        if (topicId != null) {
            topics.add(catalog.activeTopic(topicId).getId());
        } else {
            catalog.questionsById(triedDaysAgo.keySet()).forEach(question -> topics.add(mainTopic(question)));
        }
        UUID id = UUID.randomUUID();
        List<String> picked = TestSelection.pick(questions.stream()
                .filter(question -> topics.isEmpty() || topics.contains(mainTopic(question)))
                .map(question -> new Candidate(question.getId(), mainTopic(question), question.content().difficulty(),
                        question.content().estimatedMinutes(), triedDaysAgo.get(question.getId())))
                .toList(), minutes, id);
        if (picked.isEmpty()) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, "NO_QUESTIONS_LEFT",
                    "There is no question for this. You tried them all in the last two weeks, or they need more time. "
                            + "Choose another topic or a longer test.");
        }
        AssessmentType type = topicId != null ? AssessmentType.TOPIC
                : triedDaysAgo.isEmpty() ? AssessmentType.DIAGNOSTIC : AssessmentType.MIXED;
        return tests.saveAndFlush(new Assessment(id, userId, requestId, taskId, type, topicId, minutes, picked, now));
    }

    /** Closes the test first if its time is up. */
    public Assessment find(UUID userId, UUID id) {
        Assessment test = tests.lock(id, userId).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "That test does not exist."));
        if (test.isOpen() && clock.instant().isAfter(test.getEndsAt().plus(GRACE))) {
            close(test);
        }
        return test;
    }

    /** The newest first. */
    public List<Assessment> recent(UUID userId) {
        tests.findByUserIdAndStatus(userId, AssessmentStatus.OPEN).ifPresent(test -> find(userId, test.getId()));
        return tests.findTop50ByUserIdOrderByStartedAtDesc(userId);
    }

    /** An answer can be changed until the test is closed. One that comes too late is dropped and closes the test. */
    public Assessment answer(UUID userId, UUID id, int position, boolean solved, int elapsedSeconds,
            Integer confidence) {
        boolean wasOpen = tests.lock(id, userId).filter(Assessment::isOpen).isPresent();
        Assessment test = find(userId, id);
        if (!wasOpen) {
            throw new ApiException(HttpStatus.CONFLICT, "TEST_CLOSED", "This test is over, so its answers are final.");
        }
        if (test.isOpen()) {
            test.item(position).orElseThrow(() ->
                            new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "That question is not in this test."))
                    .answer(solved, Math.min(elapsedSeconds, test.getMinutes() * 60 + (int) GRACE.toSeconds()), confidence);
        }
        return test;
    }

    /** Submitting twice changes nothing. */
    public Assessment submit(UUID userId, UUID id) {
        Assessment test = find(userId, id);
        if (test.isOpen()) {
            close(test);
        }
        return test;
    }

    /** Questions without an answer lower the score of the test, but say nothing about the topic. */
    private void close(Assessment test) {
        test.close(clock.instant());
        for (AssessmentItem item : test.getItems()) {
            if (item.getSolved() != null) {
                attempts.recordInTest(test.getUserId(), item.getId(), item.getQuestionId(), test.getId(),
                        new AttemptDetails(item.getSolved() ? Outcome.INDEPENDENT : Outcome.UNSOLVED,
                                item.getElapsedSeconds(), 0, item.getConfidence(), null, null, null, false));
            }
        }
        if (test.getTaskId() != null) {
            plans.finishTest(test.getUserId(), test.getTaskId());
        }
    }

    private static String mainTopic(Question question) {
        return question.content().topicIds().getFirst();
    }
}
