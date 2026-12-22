package com.preppilot.assessment;

import static org.assertj.core.api.Assertions.assertThat;

import com.preppilot.assessment.domain.TestSelection;
import com.preppilot.assessment.domain.TestSelection.Candidate;
import com.preppilot.catalog.domain.Difficulty;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TestSelectionTest {
    private static final UUID SEED = UUID.fromString("00000000-0000-0000-0000-000000000007");

    private static List<Candidate> catalogue() {
        List<Candidate> all = new ArrayList<>();
        for (String topic : List.of("arrays", "graphs", "trees")) {
            for (Difficulty level : Difficulty.values()) {
                all.add(new Candidate(topic + "-" + level, topic, level, 15 + 10 * level.ordinal(), null));
            }
        }
        return all;
    }

    @Test
    void coversEveryTopicWithMixedDifficultyInsideTheTime() {
        List<String> picked = TestSelection.pick(catalogue(), 90, SEED);
        assertThat(picked.subList(0, 3)).extracting(id -> id.split("-")[0])
                .containsExactlyInAnyOrder("arrays", "graphs", "trees");
        assertThat(picked.subList(0, 3)).extracting(id -> id.split("-")[1])
                .containsExactlyInAnyOrder("EASY", "MEDIUM", "HARD");
        assertThat(catalogue().stream().filter(question -> picked.contains(question.id()))
                .mapToInt(Candidate::minutes).sum()).isLessThanOrEqualTo(90);
    }

    @Test
    void theSameInputGivesTheSameTestInAnyOrder() {
        List<Candidate> shuffled = catalogue();
        Collections.reverse(shuffled);
        assertThat(TestSelection.pick(shuffled, 60, SEED)).isEqualTo(TestSelection.pick(catalogue(), 60, SEED));
    }

    @Test
    void prefersNewQuestionsAndLeavesOutRecentOnes() {
        List<Candidate> candidates = List.of(
                new Candidate("recent", "arrays", Difficulty.EASY, 10, 13.0),
                new Candidate("old", "arrays", Difficulty.EASY, 10, 30.0),
                new Candidate("new", "arrays", Difficulty.HARD, 10, null));
        assertThat(TestSelection.pick(candidates, 60, SEED)).containsExactly("new", "old");
        assertThat(TestSelection.pick(candidates, 5, SEED)).isEmpty();
    }

    @Test
    void prefersTwoShortQuestionsToOneLongOne() {
        Candidate hard = new Candidate("long", "graphs", Difficulty.HARD, 40, null);
        List<Candidate> easy = List.of(new Candidate("tried", "graphs", Difficulty.EASY, 20, 30.0),
                new Candidate("tried-too", "graphs", Difficulty.EASY, 20, 40.0));
        assertThat(TestSelection.pick(List.of(hard, easy.get(0), easy.get(1)), 45, SEED))
                .containsExactlyInAnyOrder("tried", "tried-too");
        assertThat(TestSelection.pick(List.of(hard), 45, SEED)).containsExactly("long");
    }

    @Test
    void asksAtMostSixQuestions() {
        List<Candidate> many = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            many.add(new Candidate("q" + i, "t" + i, Difficulty.EASY, 5, null));
        }
        assertThat(TestSelection.pick(many, 180, SEED)).hasSize(6).doesNotHaveDuplicates();
    }
}
