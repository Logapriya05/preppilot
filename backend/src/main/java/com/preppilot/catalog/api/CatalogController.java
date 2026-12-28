package com.preppilot.catalog.api;

import com.preppilot.catalog.application.CatalogService;
import com.preppilot.catalog.application.CatalogService.QuestionFilter;
import com.preppilot.catalog.domain.Difficulty;
import com.preppilot.catalog.domain.Priority;
import com.preppilot.catalog.domain.QuestionStatus;
import com.preppilot.shared.api.PageResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class CatalogController {
    private final CatalogService catalog;

    public CatalogController(CatalogService catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/topics")
    List<TopicResponse> topics() {
        return catalog.activeTopics().stream().map(TopicResponse::from).toList();
    }

    @GetMapping("/topics/{id}")
    TopicResponse topic(@PathVariable String id) {
        return TopicResponse.from(catalog.activeTopic(id));
    }

    @GetMapping("/questions")
    PageResponse<QuestionSummary> questions(
            @RequestParam(required = false) String topic,
            @RequestParam(required = false) Difficulty difficulty,
            @RequestParam(required = false) Priority priority,
            @RequestParam(required = false) @Size(max = 100) String search,
            @RequestParam(defaultValue = "0") @Min(0) @Max(10_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        QuestionFilter filter = new QuestionFilter(QuestionStatus.ACTIVE, topic, difficulty, priority, search, null);
        return PageResponse.from(catalog.questions(filter, page, size), QuestionSummary::from);
    }

    @GetMapping("/questions/{id}")
    QuestionDetail question(@PathVariable String id) {
        return QuestionDetail.from(catalog.publishedQuestion(id));
    }
}
