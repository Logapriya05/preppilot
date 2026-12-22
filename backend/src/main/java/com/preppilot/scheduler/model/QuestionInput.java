package com.preppilot.scheduler.model;

import java.util.List;

/** The first topic is the main one. The question is planned only after all its topics have been started. */
public record QuestionInput(String id, List<String> topicIds, Level level, int minutes, int reviewMinutes) {
    public QuestionInput {
        if (minutes <= 0 || reviewMinutes <= 0 || topicIds.isEmpty()) {
            throw new IllegalArgumentException("A question needs a topic and positive durations: " + id);
        }
        topicIds = List.copyOf(topicIds);
    }

    public String mainTopic() {
        return topicIds.getFirst();
    }
}
