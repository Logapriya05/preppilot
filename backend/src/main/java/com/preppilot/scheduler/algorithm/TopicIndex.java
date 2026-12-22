package com.preppilot.scheduler.algorithm;

import com.preppilot.scheduler.model.Level;
import com.preppilot.scheduler.model.PlanningInput;
import com.preppilot.scheduler.model.QuestionInput;
import com.preppilot.scheduler.model.TopicInput;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Facts about topics that do not change while a schedule is built. */
final class TopicIndex {
    private final Map<String, TopicInput> topics = new HashMap<>();
    private final Map<String, QuestionInput> questions = new HashMap<>();
    private final Map<String, Set<String>> ancestors = new HashMap<>();
    private final Map<String, Integer> descendants = new HashMap<>();
    private final Map<String, List<QuestionInput>> available = new HashMap<>();
    private final Map<String, Integer> required = new HashMap<>();
    private final List<String> order;
    private final int mostDescendants;

    TopicIndex(PlanningInput input) {
        input.topics().forEach(topic -> topics.put(topic.id(), topic));
        input.questions().forEach(question -> questions.put(question.id(), question));
        order = TopicGraph.order(topics.values().stream()
                .collect(Collectors.toMap(TopicInput::id, TopicInput::prerequisites)));
        for (String id : order) {
            Set<String> all = new HashSet<>();
            for (String prerequisite : topics.get(id).prerequisites()) {
                if (topics.containsKey(prerequisite)) {
                    all.add(prerequisite);
                    all.addAll(ancestors.get(prerequisite));
                }
            }
            ancestors.put(id, all);
            all.forEach(ancestor -> descendants.merge(ancestor, 1, Integer::sum));
        }
        mostDescendants = descendants.values().stream().mapToInt(Integer::intValue).max().orElse(1);
        for (String id : order) {
            TopicInput topic = topics.get(id);
            List<QuestionInput> usable = topic.completed() ? List.of() : input.questions().stream()
                    .filter(question -> question.mainTopic().equals(id))
                    .filter(question -> topics.keySet().containsAll(question.topicIds()))
                    .filter(question -> !input.usedQuestions().contains(question.id()))
                    // A question that needs a later topic would wait for a topic that waits for this one.
                    .filter(question -> question.topicIds().stream().noneMatch(tag -> isAncestor(id, tag)))
                    .sorted(Comparator.comparing(QuestionInput::id))
                    .toList();
            available.put(id, usable);
            // Count only questions that need nothing beyond this topic and its groundwork, so coverage can't stall.
            long selfContained = usable.stream()
                    .filter(question -> question.topicIds().stream()
                            .allMatch(tag -> tag.equals(id) || ancestors.get(id).contains(tag)))
                    .count();
            required.put(id, topic.completed() ? 0 : (int) Math.min(topic.required(), selfContained));
        }
    }

    static boolean isHard(QuestionInput question) {
        return question != null && question.level() == Level.HARD;
    }

    /** Topics in an order that respects prerequisites. */
    List<String> order() {
        return order;
    }

    TopicInput topic(String id) {
        return topics.get(id);
    }

    QuestionInput question(String id) {
        return questions.get(id);
    }

    List<QuestionInput> available(String topicId) {
        return available.get(topicId);
    }

    int required(String topicId) {
        return required.get(topicId);
    }

    Set<String> ancestors(String topicId) {
        return ancestors.getOrDefault(topicId, Set.of());
    }

    private boolean isAncestor(String ancestor, String topicId) {
        return ancestors(topicId).contains(ancestor);
    }

    /** How many topics wait for this one, from 0 to 1. */
    double prerequisiteValue(String topicId) {
        return descendants.getOrDefault(topicId, 0) / (double) mostDescendants;
    }

    /** The least the required work can take: learning, plus each topic's shortest questions. */
    long requiredMinutes() {
        long total = 0;
        for (String id : order) {
            total += learnMinutes(id);
            total += available(id).stream().mapToInt(QuestionInput::minutes).sorted().limit(required(id)).sum();
        }
        return total;
    }

    long wantedMinutes() {
        long total = 0;
        for (String id : order) {
            total += learnMinutes(id) + available(id).stream().mapToLong(QuestionInput::minutes).sum();
        }
        return total;
    }

    int learnMinutes(String topicId) {
        TopicInput topic = topic(topicId);
        return topic.completed() ? 0 : topic.learnMinutes();
    }
}
