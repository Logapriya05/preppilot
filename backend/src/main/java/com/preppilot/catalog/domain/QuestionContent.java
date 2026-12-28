package com.preppilot.catalog.domain;

import java.time.LocalDate;
import java.util.List;

/** Everything an editor sets on a question. The first topic is the main one. The last three may be null. */
public record QuestionContent(
        String title,
        String statement,
        Difficulty difficulty,
        List<String> topicIds,
        String pattern,
        List<String> hints,
        int estimatedMinutes,
        int reviewMinutes,
        SourceType sourceType,
        String sourceUrl,
        String attribution,
        String licence,
        LocalDate verifiedOn,
        String inputLimits,
        String editorialUrl,
        String prerequisiteQuestionId,
        Priority priority) {}
