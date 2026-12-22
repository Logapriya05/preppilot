package com.preppilot.performance.api;

import com.preppilot.identity.application.AccountPrincipal;
import com.preppilot.performance.application.AnalyticsService;
import com.preppilot.performance.application.AnalyticsService.Day;
import com.preppilot.performance.application.AnalyticsService.Overview;
import com.preppilot.performance.application.AnalyticsService.TopicProgress;
import com.preppilot.performance.application.AnalyticsService.Week;
import com.preppilot.performance.application.MasteryService;
import com.preppilot.performance.domain.Confidence;
import com.preppilot.performance.domain.MasteryModel;
import java.time.Instant;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/analytics")
public class AnalyticsController {
    public record TopicsResponse(String modelVersion, List<TopicProgress> topics) {}

    public record MasteryPoint(Instant at, int score, Confidence confidence, int sampleSize) {}

    /** mastery is empty unless a topic is asked for. */
    public record TrendsResponse(List<Day> days, List<Week> weeks, List<MasteryPoint> mastery) {}

    private final AnalyticsService analytics;
    private final MasteryService mastery;

    public AnalyticsController(AnalyticsService analytics, MasteryService mastery) {
        this.analytics = analytics;
        this.mastery = mastery;
    }

    @GetMapping("/overview")
    Overview overview(@AuthenticationPrincipal AccountPrincipal me) {
        return analytics.overview(me.getId());
    }

    @GetMapping("/topics")
    TopicsResponse topics(@AuthenticationPrincipal AccountPrincipal me) {
        return new TopicsResponse(MasteryModel.VERSION, analytics.topics(me.getId()));
    }

    @GetMapping("/trends")
    TrendsResponse trends(@AuthenticationPrincipal AccountPrincipal me, @RequestParam(required = false) String topic) {
        List<MasteryPoint> points = topic == null ? List.of() : mastery.history(me.getId(), topic).stream()
                .map(snapshot -> new MasteryPoint(snapshot.getCalculatedAt(), snapshot.getScore(),
                        snapshot.getConfidence(), snapshot.getSampleSize()))
                .toList();
        return new TrendsResponse(analytics.days(me.getId()), analytics.weeks(me.getId()), points);
    }
}
