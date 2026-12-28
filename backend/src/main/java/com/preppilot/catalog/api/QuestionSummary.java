package com.preppilot.catalog.api;

import com.preppilot.catalog.domain.Difficulty;
import com.preppilot.catalog.domain.Priority;
import com.preppilot.catalog.domain.Question;
import com.preppilot.catalog.domain.QuestionContent;
import com.preppilot.catalog.domain.QuestionStatus;
import java.util.List;

public record QuestionSummary(String id, String title, Difficulty difficulty, List<String> topicIds, String pattern,
        int estimatedMinutes, QuestionStatus status, Priority priority) {
    static QuestionSummary from(Question question) {
        QuestionContent content = question.content();
        return new QuestionSummary(question.getId(), content.title(), content.difficulty(), content.topicIds(),
                content.pattern(), content.estimatedMinutes(), question.getStatus(), content.priority());
    }
}
