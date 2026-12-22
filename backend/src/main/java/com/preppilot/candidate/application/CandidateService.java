package com.preppilot.candidate.application;

import com.preppilot.candidate.domain.AvailabilityException;
import com.preppilot.candidate.domain.AvailabilityRule;
import com.preppilot.candidate.domain.CandidatePreferences;
import com.preppilot.candidate.domain.CandidateProfile;
import com.preppilot.candidate.domain.CandidateTopicRating;
import com.preppilot.candidate.domain.CandidateType;
import com.preppilot.candidate.domain.PreferenceDetails;
import com.preppilot.candidate.domain.ProfileDetails;
import com.preppilot.candidate.domain.StudyTime;
import com.preppilot.candidate.domain.TopicRating;
import com.preppilot.candidate.infrastructure.AvailabilityExceptionRepository;
import com.preppilot.candidate.infrastructure.AvailabilityRuleRepository;
import com.preppilot.candidate.infrastructure.CandidatePreferencesRepository;
import com.preppilot.candidate.infrastructure.CandidateProfileRepository;
import com.preppilot.candidate.infrastructure.CandidateTopicRatingRepository;
import com.preppilot.catalog.application.CatalogService;
import com.preppilot.catalog.domain.Topic;
import com.preppilot.shared.error.ApiException;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The candidate's goal, time and preferences. Every method takes the signed-in user's ID. */
@Service
public class CandidateService {
    /** A rough figure used only to warn about an overfull day. The scheduler will use each question's own estimate. */
    public static final int ASSUMED_MINUTES_PER_QUESTION = 30;

    static final int MAX_PLAN_DAYS = 730;
    static final int MAX_EXCEPTIONS = 366;

    private final CandidateProfileRepository profiles;
    private final CandidatePreferencesRepository preferences;
    private final AvailabilityRuleRepository rules;
    private final AvailabilityExceptionRepository exceptions;
    private final CandidateTopicRatingRepository ratings;
    private final CatalogService catalog;
    private final Clock clock;

    public CandidateService(CandidateProfileRepository profiles, CandidatePreferencesRepository preferences,
            AvailabilityRuleRepository rules, AvailabilityExceptionRepository exceptions,
            CandidateTopicRatingRepository ratings, CatalogService catalog, Clock clock) {
        this.profiles = profiles;
        this.preferences = preferences;
        this.rules = rules;
        this.exceptions = exceptions;
        this.ratings = ratings;
        this.catalog = catalog;
        this.clock = clock;
    }

    public Optional<ProfileDetails> profile(UUID userId) {
        return profiles.findById(userId).map(CandidateProfile::details);
    }

    /** The candidate's time zone, or UTC before the goal is set. */
    public ZoneId zone(UUID userId) {
        return profile(userId).map(ProfileDetails::timezone).orElse(ZoneOffset.UTC);
    }

    @Transactional
    public ProfileDetails saveProfile(UUID userId, ProfileDetails details) {
        if (details.candidateType() == CandidateType.FRESHER && details.experienceYears() != 0) {
            throw invalid("EXPERIENCE_MISMATCH", "A fresher has no years of experience.");
        }
        if (details.targetDate().isBefore(details.startDate())) {
            throw invalid("DATES_REVERSED", "The interview date must not be before the start date.");
        }
        if (details.targetDate().isBefore(LocalDate.now(clock.withZone(details.timezone())))) {
            throw invalid("TARGET_DATE_PASSED", "The interview date has already passed.");
        }
        if (details.startDate().plusDays(MAX_PLAN_DAYS).isBefore(details.targetDate())) {
            throw invalid("PLAN_TOO_LONG", "Choose an interview date within two years of the start date.");
        }
        CandidateProfile profile = profiles.findById(userId).orElseGet(() -> new CandidateProfile(userId));
        profile.update(details, clock.instant());
        return profiles.save(profile).details();
    }

    public PreferenceDetails preferences(UUID userId) {
        return preferences.findById(userId).map(CandidatePreferences::details).orElse(PreferenceDetails.DEFAULTS);
    }

    @Transactional
    public PreferenceDetails savePreferences(UUID userId, PreferenceDetails details) {
        if (details.maxHardPerDay() > details.dailyQuestionTarget()) {
            throw invalid("TOO_MANY_HARD", "Hard questions cannot be more than the daily total.");
        }
        CandidatePreferences saved = preferences.findById(userId).orElseGet(() -> new CandidatePreferences(userId));
        saved.update(details, clock.instant());
        return preferences.save(saved).details();
    }

    public Map<String, TopicRating> topicRatings(UUID userId) {
        return ratings.findByIdUserId(userId).stream().collect(Collectors.toMap(
                CandidateTopicRating::getTopicId, CandidateTopicRating::getRating, (a, b) -> a, TreeMap::new));
    }

    @Transactional
    public Map<String, TopicRating> saveTopicRatings(UUID userId, Map<String, TopicRating> chosen) {
        Set<String> known = catalog.activeTopics().stream().map(Topic::getId).collect(Collectors.toSet());
        if (!known.containsAll(chosen.keySet())) {
            throw invalid("UNKNOWN_TOPIC", "One of these topics no longer exists. Reload the page and try again.");
        }
        ratings.deleteAllFor(userId);
        ratings.saveAll(chosen.entrySet().stream()
                .map(entry -> new CandidateTopicRating(userId, entry.getKey(), entry.getValue()))
                .toList());
        return new TreeMap<>(chosen);
    }

    /** All seven days, with zero for days that were never set. */
    public Map<DayOfWeek, Integer> week(UUID userId) {
        Map<DayOfWeek, Integer> week = new EnumMap<>(DayOfWeek.class);
        for (DayOfWeek day : DayOfWeek.values()) {
            week.put(day, 0);
        }
        rules.findByIdUserId(userId).forEach(rule -> week.put(rule.getDay(), rule.getAvailableMinutes()));
        return week;
    }

    public List<AvailabilityException> exceptions(UUID userId) {
        return exceptions.findByUserIdOrderByDate(userId);
    }

    @Transactional
    public void saveWeek(UUID userId, Map<DayOfWeek, Integer> minutes) {
        for (DayOfWeek day : DayOfWeek.values()) {
            rules.save(new AvailabilityRule(userId, day, minutes.getOrDefault(day, 0)));
        }
    }

    @Transactional
    public AvailabilityException addException(UUID userId, LocalDate date, int minutes, String reason) {
        if (exceptions.existsByUserIdAndDate(userId, date)) {
            throw new ApiException(HttpStatus.CONFLICT, "DATE_ALREADY_LISTED",
                    "That date is already listed. Remove it first to change it.");
        }
        if (exceptions.countByUserId(userId) >= MAX_EXCEPTIONS) {
            throw invalid("TOO_MANY_DATES", "You can list at most " + MAX_EXCEPTIONS + " dates.");
        }
        return exceptions.save(new AvailabilityException(userId, date, minutes, reason));
    }

    @Transactional
    public void removeException(UUID userId, UUID exceptionId) {
        if (exceptions.deleteOwned(exceptionId, userId) == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "That date is no longer listed.");
        }
    }

    /** The time left from today, or from the start date if that is later. Empty until a goal is saved. */
    public Optional<StudyTime> studyTime(UUID userId) {
        return profile(userId).map(goal -> {
            LocalDate today = LocalDate.now(clock.withZone(goal.timezone()));
            LocalDate from = goal.startDate().isAfter(today) ? goal.startDate() : today;
            PreferenceDetails preferences = preferences(userId);
            Map<LocalDate, Integer> changed = exceptions(userId).stream()
                    .collect(Collectors.toMap(AvailabilityException::getDate,
                            exception -> preferences.withoutBreaks(exception.getAvailableMinutes())));
            Map<DayOfWeek, Integer> week = week(userId);
            week.replaceAll((day, minutes) -> preferences.withoutBreaks(minutes));
            return StudyTime.between(from, goal.targetDate(), week, changed);
        });
    }

    private static ApiException invalid(String code, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, code, message);
    }
}
