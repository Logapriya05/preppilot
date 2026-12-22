package com.preppilot.catalog.api;

import com.preppilot.catalog.domain.Question;
import com.preppilot.catalog.domain.QuestionContent;
import com.preppilot.catalog.domain.QuestionStatus;

public record QuestionDetail(String id, QuestionStatus status, int contentVersion, QuestionContent content) {
    static QuestionDetail from(Question question) {
        return new QuestionDetail(question.getId(), question.getStatus(), question.getContentVersion(),
                question.content());
    }
}
