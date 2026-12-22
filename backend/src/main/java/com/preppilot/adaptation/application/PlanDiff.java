package com.preppilot.adaptation.application;

import com.preppilot.adaptation.domain.Change;
import com.preppilot.adaptation.domain.Change.Kind;
import com.preppilot.adaptation.domain.Change.Reason;
import com.preppilot.planning.domain.ScheduledTask;
import com.preppilot.planning.domain.TaskStatus;
import com.preppilot.scheduler.model.PlannedTask;
import com.preppilot.scheduler.model.PlanningInput;
import com.preppilot.scheduler.model.TaskType;
import com.preppilot.scheduler.model.TopicInput;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Compares the open work of a plan with a new schedule. */
final class PlanDiff {
    private record Item(TaskType type, String topicId, String questionId, LocalDate date, int minutes) {
        String key() {
            return type + "/" + (type == TaskType.LEARN ? topicId : questionId);
        }
    }

    private final PlanningInput input;
    private final Map<String, TopicInput> topics;
    private final Set<String> weaker;
    private final Set<String> stronger;

    PlanDiff(PlanningInput input, List<String> weaker, List<String> stronger) {
        this.input = input;
        this.topics = input.topics().stream().collect(Collectors.toMap(TopicInput::id, topic -> topic));
        this.weaker = Set.copyOf(weaker);
        this.stronger = Set.copyOf(stronger);
    }

    List<Change> compare(List<ScheduledTask> current, List<PlannedTask> next) {
        Map<String, List<Item>> before = group(current.stream()
                .filter(task -> task.getStatus() == TaskStatus.PENDING)
                .map(task -> new Item(task.getType(), task.getTopicId(), task.getQuestionId(), task.getDate(),
                        task.getEstimatedMinutes())));
        Map<String, List<Item>> after = group(next.stream()
                .map(task -> new Item(task.type(), task.topicId(), task.questionId(), task.date(), task.minutes())));
        List<Change> changes = new ArrayList<>();
        before.forEach((key, old) -> {
            List<Item> now = after.getOrDefault(key, List.of());
            for (int i = 0; i < old.size(); i++) {
                changes.add(i < now.size() ? moved(old.get(i), now.get(i)) : removed(old.get(i)));
            }
        });
        after.forEach((key, now) -> now.stream().skip(before.getOrDefault(key, List.of()).size())
                .forEach(item -> changes.add(added(item))));
        changes.sort(Comparator.comparing((Change change) -> change.to() == null ? change.from() : change.to())
                .thenComparing(Change::type)
                .thenComparing(change -> change.topicId() + "/" + change.questionId()));
        return changes;
    }

    /** Items by key in date order, with the parts of one topic's learning joined. */
    private static Map<String, List<Item>> group(Stream<Item> items) {
        Map<String, List<Item>> groups = new LinkedHashMap<>();
        items.sorted(Comparator.comparing(Item::date)).forEach(item -> {
            List<Item> list = groups.computeIfAbsent(item.key(), key -> new ArrayList<>());
            if (item.type() == TaskType.LEARN && !list.isEmpty()) {
                item = new Item(item.type(), item.topicId(), null, item.date(), list.removeLast().minutes() + item.minutes());
            }
            list.add(item);
        });
        return groups;
    }

    private Change moved(Item old, Item now) {
        if (old.date().equals(now.date())) {
            return change(Kind.KEPT, now, old.date(), now.date(), Reason.UNCHANGED);
        }
        Reason reason = old.date().isBefore(input.from()) ? Reason.MISSED
                : followsRecall(now) ? Reason.RECALL
                : now.date().isBefore(old.date()) && has(weaker, now) ? Reason.NEEDS_WORK
                : Reason.MADE_TO_FIT;
        return change(Kind.MOVED, now, old.date(), now.date(), reason);
    }

    private Change added(Item item) {
        Reason reason = followsRecall(item) ? Reason.RECALL
                : has(weaker, item) ? Reason.NEEDS_WORK : Reason.MADE_TO_FIT;
        return change(Kind.ADDED, item, null, item.date(), reason);
    }

    private Change removed(Item item) {
        TopicInput topic = item.topicId() == null ? null : topics.get(item.topicId());
        Reason reason = followsRecall(item) ? Reason.RECALL
                : topic != null && topic.completed() ? Reason.TOPIC_FINISHED
                : has(stronger, item) ? Reason.GOING_WELL : Reason.MADE_TO_FIT;
        return change(Kind.REMOVED, item, item.date(), null, reason);
    }

    /** Only a question that has been done has a recall to follow. Other revisions move with their question. */
    private boolean followsRecall(Item item) {
        return item.type() == TaskType.REVISION && input.usedQuestions().contains(item.questionId());
    }

    /** A test has no topic, and a fixed set refuses to look for null. */
    private static boolean has(Set<String> topicIds, Item item) {
        return item.topicId() != null && topicIds.contains(item.topicId());
    }

    private static Change change(Kind kind, Item item, LocalDate from, LocalDate to, Reason reason) {
        return new Change(kind, item.type(), item.topicId(), item.questionId(), from, to, item.minutes(), reason);
    }
}
