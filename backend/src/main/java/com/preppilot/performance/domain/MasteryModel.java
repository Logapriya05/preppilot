package com.preppilot.performance.domain;

import com.preppilot.catalog.domain.Difficulty;
import com.preppilot.revision.domain.Recall;
import java.util.List;
import java.util.Optional;
import java.util.function.ToDoubleFunction;

/**
 * Estimates how well a topic is known, from 0 to 100. It is an estimate from self-reported results, not a measured
 * skill. The weights are judgement calls; change VERSION with any of them. docs/architecture/mastery.md explains them.
 */
public final class MasteryModel {
    public static final String VERSION = "mastery-v1";

    private static final double HALF_LIFE_DAYS = 30;
    private static final double INDEPENDENCE_WEIGHT = 0.7;
    private static final double RECALL_WEIGHT = 0.2;
    private static final double PACE_WEIGHT = 0.1;
    private static final double ON_PACE_FACTOR = 1.5;
    private static final int FAIR_SAMPLE = 3;
    private static final int GOOD_SAMPLE = 5;

    /** The newest result of one question. Older tries at it are left out, so repeating a question cannot add up. */
    public record Result(Difficulty difficulty, Outcome outcome, Integer elapsedSeconds, int estimatedMinutes,
            double ageDays) {}

    public record Review(Recall recall, double ageDays) {}

    /**
     * Each part is from 0 to 1. recall and pace are null without evidence.
     *
     * @param ceiling the most this score can reach, set by the hardest question solved without the solution
     */
    public record Estimate(int score, Confidence confidence, int sampleSize, double independence, Double recall,
            Double pace, double ceiling) {}

    private MasteryModel() {}

    /** Empty when there is no result to judge by. */
    public static Optional<Estimate> estimate(List<Result> results, List<Review> reviews) {
        List<Result> counted = results.stream().filter(result -> result.outcome() != Outcome.ABANDONED).toList();
        if (counted.isEmpty()) {
            return Optional.empty();
        }
        double independence = average(counted, MasteryModel::weight, result -> credit(result.outcome()));
        Double recall = reviews.isEmpty() ? null
                : average(reviews, review -> freshness(review.ageDays()), review -> credit(review.recall()));
        List<Result> timed = counted.stream()
                .filter(result -> result.elapsedSeconds() != null && withoutSolution(result.outcome())).toList();
        Double pace = timed.isEmpty() ? null : average(timed, MasteryModel::weight,
                result -> result.elapsedSeconds() <= result.estimatedMinutes() * 60 * ON_PACE_FACTOR ? 1 : 0);

        double sum = INDEPENDENCE_WEIGHT * independence;
        double weights = INDEPENDENCE_WEIGHT;
        if (recall != null) {
            sum += RECALL_WEIGHT * recall;
            weights += RECALL_WEIGHT;
        }
        if (pace != null) {
            sum += PACE_WEIGHT * pace;
            weights += PACE_WEIGHT;
        }
        double ceiling = counted.stream().filter(result -> withoutSolution(result.outcome()))
                .mapToDouble(result -> ceiling(result.difficulty())).max().orElse(0.3);
        int score = (int) Math.round(100 * Math.min(ceiling, sum / weights));
        Confidence confidence = counted.size() < FAIR_SAMPLE ? Confidence.PROVISIONAL
                : counted.size() < GOOD_SAMPLE ? Confidence.FAIR : Confidence.GOOD;
        return Optional.of(new Estimate(score, confidence, counted.size(), independence, recall, pace, ceiling));
    }

    private static <T> double average(List<T> items, ToDoubleFunction<T> weight, ToDoubleFunction<T> value) {
        double total = items.stream().mapToDouble(weight).sum();
        return items.stream().mapToDouble(item -> weight.applyAsDouble(item) * value.applyAsDouble(item)).sum() / total;
    }

    private static double weight(Result result) {
        return freshness(result.ageDays()) * switch (result.difficulty()) {
            case EASY -> 1;
            case MEDIUM -> 2;
            case HARD -> 3;
        };
    }

    private static double freshness(double ageDays) {
        return Math.pow(0.5, Math.max(0, ageDays) / HALF_LIFE_DAYS);
    }

    private static boolean withoutSolution(Outcome outcome) {
        return outcome == Outcome.INDEPENDENT || outcome == Outcome.HINT_ASSISTED;
    }

    private static double credit(Outcome outcome) {
        return switch (outcome) {
            case INDEPENDENT -> 1;
            case HINT_ASSISTED -> 0.6;
            case EDITORIAL_ASSISTED -> 0.3;
            case UNSOLVED, ABANDONED -> 0;
        };
    }

    private static double credit(Recall recall) {
        return switch (recall) {
            case AGAIN -> 0;
            case HARD -> 0.5;
            case GOOD -> 0.9;
            case EASY -> 1;
        };
    }

    private static double ceiling(Difficulty difficulty) {
        return switch (difficulty) {
            case EASY -> 0.6;
            case MEDIUM -> 0.85;
            case HARD -> 1;
        };
    }
}
