package com.preppilot.candidate.api;

import com.preppilot.candidate.application.CandidateService;
import com.preppilot.candidate.domain.ProfileDetails;
import com.preppilot.candidate.domain.StudyTime;
import com.preppilot.identity.application.AccountPrincipal;
import com.preppilot.shared.error.ApiException;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me")
public class CandidateController {
    private final CandidateService candidates;

    public CandidateController(CandidateService candidates) {
        this.candidates = candidates;
    }

    @GetMapping("/profile")
    ProfilePayload profile(@AuthenticationPrincipal AccountPrincipal me) {
        return candidates.profile(me.getId())
                .map(ProfilePayload::from)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "PROFILE_NOT_SET", "No goal is saved yet."));
    }

    @PutMapping("/profile")
    ProfilePayload saveProfile(@AuthenticationPrincipal AccountPrincipal me, @Valid @RequestBody ProfilePayload body) {
        return ProfilePayload.from(candidates.saveProfile(me.getId(), body.toDetails()));
    }

    @GetMapping("/preferences")
    PreferencesPayload preferences(@AuthenticationPrincipal AccountPrincipal me) {
        return PreferencesPayload.from(candidates.preferences(me.getId()));
    }

    @PutMapping("/preferences")
    PreferencesPayload savePreferences(@AuthenticationPrincipal AccountPrincipal me,
            @Valid @RequestBody PreferencesPayload body) {
        return PreferencesPayload.from(candidates.savePreferences(me.getId(), body.toDetails()));
    }

    @GetMapping("/availability")
    AvailabilityResponse availability(@AuthenticationPrincipal AccountPrincipal me) {
        return new AvailabilityResponse(
                candidates.week(me.getId()),
                candidates.exceptions(me.getId()).stream()
                        .map(AvailabilityResponse.ExceptionResponse::from)
                        .toList());
    }

    @PutMapping("/availability")
    AvailabilityResponse saveWeek(@AuthenticationPrincipal AccountPrincipal me, @Valid @RequestBody WeekPayload body) {
        candidates.saveWeek(me.getId(), body.minutes());
        return availability(me);
    }

    @PostMapping("/availability/exceptions")
    @ResponseStatus(HttpStatus.CREATED)
    AvailabilityResponse.ExceptionResponse addException(@AuthenticationPrincipal AccountPrincipal me,
            @Valid @RequestBody ExceptionRequest body) {
        String reason = body.reason() == null || body.reason().isBlank() ? null : body.reason().strip();
        return AvailabilityResponse.ExceptionResponse.from(
                candidates.addException(me.getId(), body.date(), body.availableMinutes(), reason));
    }

    @DeleteMapping("/availability/exceptions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removeException(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        candidates.removeException(me.getId(), id);
    }

    @GetMapping("/topics")
    TopicRatingsPayload topicRatings(@AuthenticationPrincipal AccountPrincipal me) {
        return new TopicRatingsPayload(candidates.topicRatings(me.getId()));
    }

    @PutMapping("/topics")
    TopicRatingsPayload saveTopicRatings(@AuthenticationPrincipal AccountPrincipal me,
            @Valid @RequestBody TopicRatingsPayload body) {
        return new TopicRatingsPayload(candidates.saveTopicRatings(me.getId(), body.ratings()));
    }

    @GetMapping("/setup")
    SetupResponse setup(@AuthenticationPrincipal AccountPrincipal me) {
        ProfileDetails goal = candidates.profile(me.getId()).orElse(null);
        if (goal == null) {
            return new SetupResponse(false, null, 0, 0, null);
        }
        StudyTime time = candidates.studyTime(me.getId()).orElseThrow();
        int questions = candidates.preferences(me.getId()).dailyQuestionTarget();
        int perQuestion = CandidateService.ASSUMED_MINUTES_PER_QUESTION;
        boolean crowded = time.studyDays() > 0 && questions * perQuestion > time.shortestStudyDayMinutes();
        return new SetupResponse(true, goal.targetDate(), time.studyDays(), time.totalMinutes(),
                crowded ? new SetupResponse.CrowdedDay(time.shortestStudyDayMinutes(), questions, perQuestion) : null);
    }
}
