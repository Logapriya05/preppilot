package com.preppilot.scheduler.algorithm;

import com.preppilot.scheduler.model.PlanningInput;
import com.preppilot.scheduler.model.QuestionInput;
import com.preppilot.scheduler.model.RevisionDue;
import java.time.temporal.ChronoUnit;

/**
 * Estimated minutes of work, before any of it is placed.
 *
 * @param wanted required work plus every optional question
 * @param revision every revision of every question, and the ones already due
 */
record TimeDemand(long required, long wanted, long revision, long tests) {

    static TimeDemand of(PlanningInput input, TopicIndex topics, Policy policy) {
        long revision = input.revisionsDue().stream().mapToLong(RevisionDue::minutes).sum();
        for (String id : topics.order()) {
            for (QuestionInput question : topics.available(id)) {
                revision += (long) question.reviewMinutes() * input.revisionGaps().size();
            }
        }
        long days = ChronoUnit.DAYS.between(input.from(), input.to()) + 1;
        long tests = input.assessments() ? days / policy.testEveryDays() * policy.testMinutes() : 0;
        return new TimeDemand(topics.requiredMinutes(), topics.wantedMinutes(), revision, tests);
    }
}
