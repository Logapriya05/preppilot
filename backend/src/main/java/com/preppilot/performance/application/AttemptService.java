package com.preppilot.performance.application;

import com.preppilot.candidate.application.CandidateService;
import com.preppilot.candidate.domain.ProfileDetails;
import com.preppilot.catalog.application.CatalogService;
import com.preppilot.performance.domain.AttemptDetails;
import com.preppilot.performance.domain.Outcome;
import com.preppilot.performance.domain.QuestionAttempt;
import com.preppilot.performance.infrastructure.QuestionAttemptRepository;
import com.preppilot.planning.application.PlanService;
import com.preppilot.revision.application.RevisionService;
import com.preppilot.revision.domain.Practised;
import com.preppilot.scheduler.model.TaskType;
import com.preppilot.shared.error.ApiException;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Records attempts. One transaction saves the attempt, finishes its task, plans the revision and updates mastery. */
@Service
@Transactional(readOnly = true)
public class AttemptService {
    private final QuestionAttemptRepository attempts;
    private final CatalogService catalog;
    private final CandidateService candidates;
    private final PlanService plans;
    private final RevisionService revisions;
    private final MasteryService mastery;
    private final Clock clock;

    public AttemptService(QuestionAttemptRepository attempts, CatalogService catalog, CandidateService candidates,
            PlanService plans, RevisionService revisions, MasteryService mastery, Clock clock) {
        this.attempts = attempts;
        this.catalog = catalog;
        this.candidates = candidates;
        this.plans = plans;
        this.revisions = revisions;
        this.mastery = mastery;
        this.clock = clock;
    }

    /** Sending the same request ID again returns the first attempt, so a retry never counts twice. */
    @Transactional
    public QuestionAttempt record(UUID userId, UUID requestId, String questionId, UUID taskId, AttemptDetails details) {
        return record(userId, requestId, questionId, taskId, null, details);
    }

    /** Records one question of a timed test. */
    @Transactional
    public QuestionAttempt recordInTest(UUID userId, UUID requestId, String questionId, UUID assessmentId,
            AttemptDetails details) {
        return record(userId, requestId, questionId, null, assessmentId, details);
    }

    private QuestionAttempt record(UUID userId, UUID requestId, String questionId, UUID taskId, UUID assessmentId,
            AttemptDetails details) {
        Optional<QuestionAttempt> earlier = attempts.findByUserIdAndRequestId(userId, requestId);
        if (earlier.isPresent()) {
            return earlier.get();
        }
        catalog.publishedQuestion(questionId);
        if (details.outcome() == Outcome.INDEPENDENT && details.hintsUsed() > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "HINTS_WERE_USED",
                    "You opened a hint, so this counts as solved with hints.");
        }
        if (details.outcome() == Outcome.INDEPENDENT && details.solutionSeen()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "SOLUTION_WAS_SEEN",
                    "You opened the solution, so this counts as solved after reading it.");
        }
        // An abandoned question still has to be done, so its task stays open.
        UUID task = details.outcome() == Outcome.ABANDONED
                ? null : plans.finish(userId, taskId, TaskType.PRACTICE, questionId).orElse(null);
        QuestionAttempt attempt = attempts.saveAndFlush(new QuestionAttempt(userId, questionId, task, assessmentId, requestId,
                candidates.profile(userId).map(ProfileDetails::language).orElse(null), details, clock.instant()));
        if (details.outcome() != Outcome.ABANDONED) {
            revisions.start(userId, questionId, attempt.getId(), switch (details.outcome()) {
                case INDEPENDENT -> Practised.ALONE;
                case HINT_ASSISTED, EDITORIAL_ASSISTED -> Practised.WITH_HELP;
                default -> Practised.NOT_SOLVED;
            });
            mastery.recalculate(userId, questionId);
        }
        return attempt;
    }

    public Page<QuestionAttempt> recent(UUID userId, int page, int size) {
        return attempts.findByUserIdOrderByAttemptedAtDescIdDesc(userId, PageRequest.of(page, size));
    }

    public List<QuestionAttempt> ofQuestion(UUID userId, String questionId) {
        return attempts.findByUserIdAndQuestionIdOrderByAttemptedAtDescIdDesc(userId, questionId);
    }

    /** Oldest first. */
    public List<QuestionAttempt> all(UUID userId) {
        return attempts.findByUserIdOrderByAttemptedAtAscIdAsc(userId);
    }
}
