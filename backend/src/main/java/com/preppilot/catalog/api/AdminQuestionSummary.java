package com.preppilot.catalog.api;

import com.preppilot.catalog.domain.Difficulty;
import com.preppilot.catalog.domain.Question;
import com.preppilot.catalog.domain.QuestionContent;
import com.preppilot.catalog.domain.QuestionStatus;
import com.preppilot.catalog.domain.SourceType;
import java.time.LocalDate;
import java.util.List;

public record AdminQuestionSummary(String id, String title, Difficulty difficulty, List<String> topicIds,
        QuestionStatus status, SourceType sourceType, LocalDate verifiedOn) {
    static AdminQuestionSummary from(Question question) {
        QuestionContent content = question.content();
        return new AdminQuestionSummary(question.getId(), content.title(), content.difficulty(), content.topicIds(),
                question.getStatus(), content.sourceType(), content.verifiedOn());
    }
}
