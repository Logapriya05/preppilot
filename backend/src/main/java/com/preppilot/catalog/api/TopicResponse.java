package com.preppilot.catalog.api;

import com.preppilot.catalog.domain.Topic;
import java.util.List;

public record TopicResponse(String id, String parentId, String name, String description, int learnMinutes,
        int position, boolean active, List<String> prerequisites) {
    static TopicResponse from(Topic topic) {
        return new TopicResponse(topic.getId(), topic.getParentId(), topic.getName(), topic.getDescription(),
                topic.getLearnMinutes(), topic.getPosition(), topic.isActive(),
                topic.getPrerequisites().stream().sorted().toList());
    }
}
