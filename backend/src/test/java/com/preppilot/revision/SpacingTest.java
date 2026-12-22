package com.preppilot.revision;

import static org.assertj.core.api.Assertions.assertThat;

import com.preppilot.candidate.domain.RevisionPolicy;
import com.preppilot.revision.domain.Practised;
import com.preppilot.revision.domain.Recall;
import com.preppilot.revision.domain.Spacing;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SpacingTest {
    @ParameterizedTest
    @CsvSource({
        "LIGHT, ALONE, 7", "LIGHT, WITH_HELP, 3", "LIGHT, NOT_SOLVED, 1",
        "STANDARD, ALONE, 3", "STANDARD, WITH_HELP, 1", "STANDARD, NOT_SOLVED, 1",
        "FREQUENT, ALONE, 2", "FREQUENT, WITH_HELP, 1", "FREQUENT, NOT_SOLVED, 1"
    })
    void firstIntervalDependsOnPolicyAndResult(RevisionPolicy policy, Practised practised, int days) {
        assertThat(Spacing.first(policy, practised)).isEqualTo(days);
    }

    @ParameterizedTest
    @CsvSource({
        "10, AGAIN, 1", "10, HARD, 6", "10, GOOD, 25", "10, EASY, 40",
        "1, HARD, 1", "1, GOOD, 3", "40, GOOD, 60", "60, EASY, 60"
    })
    void nextIntervalFollowsRecall(int days, Recall recall, int next) {
        assertThat(Spacing.next(days, recall)).isEqualTo(next);
    }

    @Test
    void betterRecallNeverComesBackSooner() {
        for (int days = 1; days <= Spacing.LONGEST; days++) {
            int previous = 0;
            for (Recall recall : Recall.values()) {
                assertThat(Spacing.next(days, recall)).isBetween(Math.max(1, previous), Spacing.LONGEST);
                previous = Spacing.next(days, recall);
            }
        }
    }
}
