package com.preppilot.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.preppilot.scheduler.algorithm.TopicGraph;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TopicGraphTest {
    @Test
    void putsPrerequisitesFirstAndBreaksTiesAlphabetically() {
        assertThat(TopicGraph.order(Map.of("d", Set.of("b", "c"), "c", Set.of("a"), "b", Set.of("a"), "a", Set.of())))
                .containsExactly("a", "b", "c", "d");
    }

    @Test
    void namesTheTopicsInACycleAndWhatDependsOnThem() {
        var cycle = catchThrowableOfType(TopicGraph.CycleException.class, () -> TopicGraph.order(
                Map.of("a", Set.of(), "b", Set.of("a", "c"), "c", Set.of("b"), "d", Set.of("c"))));
        assertThat(cycle.topics()).containsExactly("b", "c", "d");
    }

    @Test
    void ignoresPrerequisitesOutsideTheGraph() {
        assertThat(TopicGraph.order(Map.of("b", Set.of("gone")))).containsExactly("b");
    }
}
