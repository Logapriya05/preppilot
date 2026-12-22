package com.preppilot.revision.application;

import com.preppilot.candidate.application.CandidateService;
import com.preppilot.planning.application.PlanService;
import com.preppilot.planning.domain.ScheduledTask;
import com.preppilot.revision.domain.Practised;
import com.preppilot.revision.domain.Recall;
import com.preppilot.revision.domain.RevisionItem;
import com.preppilot.revision.domain.RevisionMove;
import com.preppilot.revision.domain.RevisionStatus;
import com.preppilot.revision.domain.Spacing;
import com.preppilot.revision.infrastructure.RevisionItemRepository;
import com.preppilot.revision.infrastructure.RevisionMoveRepository;
import com.preppilot.scheduler.model.TaskType;
import com.preppilot.shared.error.ApiException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Keeps one open review for each practised question. */
@Service
@Transactional(readOnly = true)
public class RevisionService {
    private final RevisionItemRepository items;
    private final RevisionMoveRepository moves;
    private final CandidateService candidates;
    private final PlanService plans;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public RevisionService(RevisionItemRepository items, RevisionMoveRepository moves, CandidateService candidates,
            PlanService plans, ApplicationEventPublisher events, Clock clock) {
        this.items = items;
        this.moves = moves;
        this.candidates = candidates;
        this.plans = plans;
        this.events = events;
        this.clock = clock;
    }

    /** Starts the chain for a question, or starts it again after a new attempt. */
    @Transactional
    public void start(UUID userId, String questionId, UUID attemptId, Practised practised) {
        items.findByUserIdAndQuestionIdAndStatus(userId, questionId, RevisionStatus.ACTIVE).ifPresent(open -> {
            open.replace(clock.instant());
            // Written now, so the database never sees two open reviews of one question.
            items.flush();
        });
        int days = Spacing.first(candidates.preferences(userId).revisionPolicy(), practised);
        items.saveAndFlush(new RevisionItem(userId, questionId, attemptId, today(userId), days, clock.instant()));
    }

    @Transactional
    public RevisionItem complete(UUID userId, UUID itemId, Recall recall) {
        RevisionItem item = requireActive(userId, itemId);
        plans.finish(userId, null, TaskType.REVISION, item.getQuestionId());
        return complete(userId, item, recall);
    }

    /** The same, starting from a revision task in the plan. */
    @Transactional
    public RevisionItem completeTask(UUID userId, UUID taskId, Recall recall) {
        ScheduledTask task = plans.requireEditable(userId, taskId);
        if (task.getType() != TaskType.REVISION) {
            throw new ApiException(HttpStatus.CONFLICT, "NOT_A_REVISION", "That task is not a revision.");
        }
        RevisionItem item = items.findByUserIdAndQuestionIdAndStatus(
                        userId, task.getQuestionId(), RevisionStatus.ACTIVE)
                .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT, "NOT_PRACTISED",
                        "You haven’t practised this question yet, so there is nothing to revise."));
        plans.finish(userId, taskId, TaskType.REVISION, task.getQuestionId());
        return complete(userId, item, recall);
    }

    private RevisionItem complete(UUID userId, RevisionItem item, Recall recall) {
        RevisionItem next = item.complete(recall, today(userId), clock.instant());
        items.flush();
        items.saveAndFlush(next);
        events.publishEvent(new RecallRecorded(userId, item.getQuestionId()));
        return next;
    }

    @Transactional
    public RevisionItem move(UUID userId, UUID itemId, LocalDate day, String reason) {
        RevisionItem item = requireActive(userId, itemId);
        LocalDate today = today(userId);
        if (day.isBefore(today) || day.isAfter(today.plusDays(Spacing.LONGEST))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_DATE",
                    "Choose a day from today up to " + Spacing.LONGEST + " days ahead.");
        }
        moves.save(new RevisionMove(item, day, reason, clock.instant()));
        item.moveTo(day);
        return item;
    }

    /** Every open review, the earliest first. */
    public List<RevisionItem> active(UUID userId) {
        return items.findByUserIdAndStatusOrderByDueOnAscQuestionIdAsc(userId, RevisionStatus.ACTIVE);
    }

    /** Finished reviews, the newest first. */
    public List<RevisionItem> done(UUID userId) {
        return items.findByUserIdAndStatusOrderByClosedAtDescIdDesc(userId, RevisionStatus.DONE);
    }

    public LocalDate today(UUID userId) {
        return LocalDate.now(clock.withZone(candidates.zone(userId)));
    }

    private RevisionItem requireActive(UUID userId, UUID itemId) {
        RevisionItem item = items.findByIdAndUserId(itemId, userId).orElseThrow(
                () -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "That revision does not exist."));
        if (item.getStatus() != RevisionStatus.ACTIVE) {
            throw new ApiException(HttpStatus.CONFLICT, "REVISION_CLOSED", "That revision is already recorded.");
        }
        return item;
    }
}
