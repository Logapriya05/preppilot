package com.preppilot.scheduler.algorithm;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.TreeSet;

/** The prerequisite graph. Order is stable: among topics that are ready, the alphabetically first comes first. */
public final class TopicGraph {
    private TopicGraph() {}

    /** Thrown with the topics that cannot be ordered because they depend on each other. */
    public static final class CycleException extends RuntimeException {
        private final List<String> topics;

        CycleException(Collection<String> topics) {
            super("Topics depend on each other: " + String.join(", ", topics));
            this.topics = List.copyOf(topics);
        }

        public List<String> topics() {
            return topics;
        }
    }

    /**
     * Orders topics so that every prerequisite comes first. Prerequisites that are not themselves keys are ignored.
     * Takes O((V + E) log V).
     */
    public static List<String> order(Map<String, ? extends Set<String>> prerequisites) {
        Map<String, Integer> waitingFor = new HashMap<>();
        Map<String, List<String>> unlocks = new HashMap<>();
        PriorityQueue<String> ready = new PriorityQueue<>();
        prerequisites.forEach((topic, required) -> {
            int count = 0;
            for (String prerequisite : required) {
                if (prerequisites.containsKey(prerequisite)) {
                    unlocks.computeIfAbsent(prerequisite, key -> new ArrayList<>()).add(topic);
                    count++;
                }
            }
            waitingFor.put(topic, count);
            if (count == 0) {
                ready.add(topic);
            }
        });
        List<String> ordered = new ArrayList<>();
        while (!ready.isEmpty()) {
            String topic = ready.poll();
            ordered.add(topic);
            for (String next : unlocks.getOrDefault(topic, List.of())) {
                if (waitingFor.merge(next, -1, Integer::sum) == 0) {
                    ready.add(next);
                }
            }
        }
        if (ordered.size() < prerequisites.size()) {
            Set<String> stuck = new TreeSet<>(prerequisites.keySet());
            stuck.removeAll(new HashSet<>(ordered));
            throw new CycleException(stuck);
        }
        return ordered;
    }
}
