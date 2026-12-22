package com.preppilot.performance;

import static com.preppilot.catalog.domain.Difficulty.EASY;
import static com.preppilot.catalog.domain.Difficulty.HARD;
import static com.preppilot.catalog.domain.Difficulty.MEDIUM;
import static com.preppilot.performance.domain.Outcome.ABANDONED;
import static com.preppilot.performance.domain.Outcome.EDITORIAL_ASSISTED;
import static com.preppilot.performance.domain.Outcome.HINT_ASSISTED;
import static com.preppilot.performance.domain.Outcome.INDEPENDENT;
import static com.preppilot.performance.domain.Outcome.UNSOLVED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.preppilot.catalog.domain.Difficulty;
import com.preppilot.performance.domain.Confidence;
import com.preppilot.performance.domain.MasteryModel;
import com.preppilot.performance.domain.MasteryModel.Estimate;
import com.preppilot.performance.domain.MasteryModel.Result;
import com.preppilot.performance.domain.MasteryModel.Review;
import com.preppilot.performance.domain.Outcome;
import com.preppilot.revision.domain.Recall;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class MasteryModelTest {
    @Test
    void noEvidenceGivesNoEstimate() {
        assertThat(MasteryModel.estimate(List.of(), List.of())).isEmpty();
        assertThat(MasteryModel.estimate(List.of(result(EASY, ABANDONED)), List.of())).isEmpty();
    }

    @Test
    void manyEasyQuestionsStayBelowAFewHarderOnes() {
        Estimate easy = estimate(Collections.nCopies(30, result(EASY, INDEPENDENT)));
        Estimate harder = estimate(List.of(result(MEDIUM, INDEPENDENT), result(MEDIUM, INDEPENDENT)));
        assertThat(easy.score()).isEqualTo(60);
        assertThat(harder.score()).isEqualTo(85);
        assertThat(estimate(List.of(result(HARD, INDEPENDENT))).score()).isEqualTo(100);
    }

    @Test
    void helpLowersTheEstimate() {
        // Weighted by difficulty: (2 * 1 + 2 * 0.6 + 1 * 0.3 + 3 * 0) / 8
        Estimate mixed = estimate(List.of(result(MEDIUM, INDEPENDENT), result(MEDIUM, HINT_ASSISTED),
                result(EASY, EDITORIAL_ASSISTED), result(HARD, UNSOLVED)));
        assertThat(mixed.independence()).isCloseTo(0.4375, within(1e-9));
        assertThat(mixed.score()).isEqualTo(44);
    }

    @Test
    void readingTheSolutionNeverReachesAPassingEstimate() {
        assertThat(estimate(Collections.nCopies(9, result(HARD, EDITORIAL_ASSISTED))).score()).isEqualTo(30);
    }

    @Test
    void olderResultsCountLess() {
        Estimate improving = estimate(List.of(aged(UNSOLVED, 60), aged(INDEPENDENT, 0)));
        Estimate fading = estimate(List.of(aged(INDEPENDENT, 60), aged(UNSOLVED, 0)));
        assertThat(improving.independence()).isCloseTo(0.8, within(1e-9));
        assertThat(fading.independence()).isCloseTo(0.2, within(1e-9));
    }

    @Test
    void recallAndPaceAdjustTheEstimate() {
        List<Result> onTime = List.of(new Result(HARD, INDEPENDENT, 60 * 60, 40, 0));
        List<Result> slow = List.of(new Result(HARD, INDEPENDENT, 61 * 60, 40, 0));
        assertThat(estimate(onTime).score()).isEqualTo(100);
        assertThat(estimate(slow).score()).isEqualTo(88);
        Estimate forgot = MasteryModel.estimate(onTime, List.of(new Review(Recall.AGAIN, 0))).orElseThrow();
        assertThat(forgot.score()).isEqualTo(80);
    }

    @Test
    void smallSamplesAreProvisional() {
        assertThat(estimate(Collections.nCopies(2, result(EASY, INDEPENDENT))).confidence())
                .isEqualTo(Confidence.PROVISIONAL);
        assertThat(estimate(Collections.nCopies(3, result(EASY, INDEPENDENT))).confidence()).isEqualTo(Confidence.FAIR);
        assertThat(estimate(Collections.nCopies(5, result(EASY, INDEPENDENT))).confidence()).isEqualTo(Confidence.GOOD);
    }

    private static Estimate estimate(List<Result> results) {
        return MasteryModel.estimate(results, List.of()).orElseThrow();
    }

    private static Result result(Difficulty difficulty, Outcome outcome) {
        return new Result(difficulty, outcome, null, 30, 0);
    }

    private static Result aged(Outcome outcome, double days) {
        return new Result(HARD, outcome, null, 30, days);
    }
}
