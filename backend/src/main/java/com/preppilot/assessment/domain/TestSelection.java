package com.preppilot.assessment.domain;

import com.preppilot.catalog.domain.Difficulty;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Picks the questions of a test. It goes round the topics, and in each takes a question that was never tried before
 * one that was, then the difficulty used least so far, the easiest first. The seed settles ties, so the same input
 * gives the same test.
 * Change VERSION with any of these rules.
 */
public final class TestSelection {
    public static final String VERSION = "test-selection-v2";

    private static final int MOST_QUESTIONS = 6;
    private static final double REST_DAYS = 14;

    /** triedDaysAgo is null for a question that was never tried. */
    public record Candidate(String id, String topicId, Difficulty difficulty, int minutes, Double triedDaysAgo) {}

    private TestSelection() {}

    /** Question IDs in the order to ask them. Questions tried in the last two weeks are left out. */
    public static List<String> pick(List<Candidate> candidates, int minutes, UUID seed) {
        List<String> picked = fill(candidates, minutes, seed);
        if (picked.size() == 1) {
            // One long question says little, so two short ones are better if there are any.
            List<String> shorter = fill(
                    candidates.stream().filter(question -> question.minutes() <= minutes / 2).toList(), minutes, seed);
            return shorter.size() > 1 ? shorter : picked;
        }
        return picked;
    }

    private static List<String> fill(List<Candidate> candidates, int minutes, UUID seed) {
        List<Candidate> left = new ArrayList<>(candidates.stream()
                .filter(question -> question.triedDaysAgo() == null || question.triedDaysAgo() >= REST_DAYS).toList());
        List<String> topics = left.stream().map(Candidate::topicId).distinct()
                .sorted(Comparator.comparing(topic -> rank(seed, topic))).toList();
        Map<Difficulty, Integer> used = new EnumMap<>(Difficulty.class);
        List<String> picked = new ArrayList<>();
        int room = minutes;
        boolean found = true;
        while (found) {
            found = false;
            for (String topic : topics) {
                int space = room;
                Optional<Candidate> next = left.stream()
                        .filter(question -> question.topicId().equals(topic) && question.minutes() <= space)
                        .min(Comparator.comparing((Candidate question) -> question.triedDaysAgo() != null)
                                .thenComparing(question -> used.getOrDefault(question.difficulty(), 0))
                                .thenComparing(Candidate::difficulty)
                                .thenComparing(question -> rank(seed, question.id())));
                if (next.isPresent() && picked.size() < MOST_QUESTIONS) {
                    left.remove(next.get());
                    picked.add(next.get().id());
                    used.merge(next.get().difficulty(), 1, Integer::sum);
                    room -= next.get().minutes();
                    found = true;
                }
            }
        }
        return picked;
    }

    /** A fixed but arbitrary order for each seed. */
    private static UUID rank(UUID seed, String id) {
        return UUID.nameUUIDFromBytes((seed + id).getBytes(StandardCharsets.UTF_8));
    }
}
