package com.preppilot.planning.application;

import com.preppilot.candidate.application.CandidateService;
import com.preppilot.candidate.domain.AvailabilityException;
import com.preppilot.candidate.domain.PreferenceDetails;
import com.preppilot.candidate.domain.ProfileDetails;
import com.preppilot.candidate.domain.SelfRatedLevel;
import com.preppilot.candidate.domain.TopicRating;
import com.preppilot.catalog.application.CatalogService;
import com.preppilot.catalog.domain.Priority;
import com.preppilot.catalog.domain.Question;
import com.preppilot.catalog.domain.Topic;
import com.preppilot.planning.domain.Basis;
import com.preppilot.planning.domain.PlanSnapshot;
import com.preppilot.scheduler.model.Earlier;
import com.preppilot.scheduler.model.Level;
import com.preppilot.scheduler.model.Pace;
import com.preppilot.scheduler.model.PlanningInput;
import com.preppilot.scheduler.model.QuestionInput;
import com.preppilot.scheduler.model.TopicInput;
import com.preppilot.shared.error.ApiException;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** Turns a candidate's saved answers and the live catalogue into a scheduler input. */
@Component
public class PlanningInputs {
    /** The same for every topic, because we hold no evidence about what a role or company asks. */
    private static final double RELEVANCE = 0.5;

    private final CandidateService candidates;
    private final CatalogService catalog;
    private final Clock clock;

    public PlanningInputs(CandidateService candidates, CatalogService catalog, Clock clock) {
        this.candidates = candidates;
        this.catalog = catalog;
        this.clock = clock;
    }

    public PlanSnapshot forNewPlan(UUID userId) {
        ProfileDetails goal = candidates.profile(userId).orElseThrow(() -> new ApiException(
                HttpStatus.CONFLICT, "GOAL_NOT_SET", "Set your goal before making a plan."));
        LocalDate today = LocalDate.now(clock.withZone(goal.timezone()));
        LocalDate from = goal.startDate().isAfter(today) ? goal.startDate() : today;
        if (goal.targetDate().isBefore(from)) {
            throw new ApiException(HttpStatus.CONFLICT, "TARGET_DATE_PASSED",
                    "Your interview date has passed. Set a new one before making a plan.");
        }
        PreferenceDetails preferences = candidates.preferences(userId);
        Map<String, TopicRating> ratings = candidates.topicRatings(userId);
        Map<DayOfWeek, Integer> week = new EnumMap<>(candidates.week(userId));
        week.replaceAll((day, minutes) -> preferences.withoutBreaks(minutes));
        List<Topic> topics = catalog.activeTopics();
        PlanningInput input = new PlanningInput(
                from,
                goal.targetDate(),
                week,
                candidates.exceptions(userId).stream().collect(Collectors.toMap(
                        AvailabilityException::getDate,
                        exception -> preferences.withoutBreaks(exception.getAvailableMinutes()))),
                topics.stream()
                        .map(topic -> topicInput(topic, ratings.get(topic.getId()), goal.selfRatedLevel()))
                        .toList(),
                questions(Priority.MUST),
                Set.of(),
                List.of(),
                List.of(),
                preferences.dailyQuestionTarget(),
                preferences.maxHardPerDay(),
                Pace.valueOf(preferences.difficultyPolicy().name()),
                switch (preferences.revisionPolicy()) {
                    case LIGHT -> List.of(7);
                    case STANDARD -> List.of(3, 10);
                    case FREQUENT -> List.of(2, 7, 21);
                },
                preferences.includeAssessments(),
                Earlier.NOTHING);
        return new PlanSnapshot(goal.targetRole(), goal.targetCompany(), goal.language(), goal.timezone().getId(),
                PreferenceDetails.POLICY_VERSION, PlanSnapshot.FORMAT, topics.stream().collect(Collectors.toMap(Topic::getId,
                        topic -> ratings.containsKey(topic.getId()) ? Basis.OWN_RATING : Basis.LEVEL)), input);
    }

    /** The manual baseline: with no attempts yet, the candidate's own rating stands in for evidence. */
    private static TopicInput topicInput(Topic topic, TopicRating rating, SelfRatedLevel level) {
        double weakness = rating == null
                ? switch (level) {
                    case BEGINNER -> 0.8;
                    case INTERMEDIATE -> 0.65;
                    case ADVANCED -> 0.5;
                }
                : switch (rating) {
                    case WEAK -> 1;
                    case COMFORTABLE -> 0.3;
                    case COMPLETED -> 0;
                };
        int learnMinutes = rating == TopicRating.COMFORTABLE || rating == TopicRating.COMPLETED
                ? 0 : topic.getLearnMinutes();
        int required = rating == TopicRating.WEAK ? 3 : rating == TopicRating.COMFORTABLE ? 1 : 2;
        return new TopicInput(topic.getId(), topic.getPrerequisites(), weakness, RELEVANCE, learnMinutes, required, 0,
                rating == TopicRating.COMPLETED);
    }

    public List<QuestionInput> questions(Priority priority) {
        return catalog.activeQuestions(priority).stream().map(PlanningInputs::questionInput).toList();
    }

    private static QuestionInput questionInput(Question question) {
        var content = question.content();
        return new QuestionInput(question.getId(), content.topicIds(), Level.valueOf(content.difficulty().name()),
                content.estimatedMinutes(), content.reviewMinutes());
    }
}
