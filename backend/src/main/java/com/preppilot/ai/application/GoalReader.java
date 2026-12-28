package com.preppilot.ai.application;

import com.preppilot.ai.domain.AiFeature;
import com.preppilot.catalog.application.CatalogService;
import com.preppilot.catalog.domain.Topic;
import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Turns a sentence about a goal into a draft for the setup form. It saves nothing: the candidate checks the draft, and
 * the usual setup requests validate and store it. The AI only reads; dates are worked out here.
 */
@Service
public class GoalReader {
    private static final int LONGEST_DAYS = 730;
    private static final int LONGEST_DAY_MINUTES = 720;

    enum Unit { DAYS, WEEKS, MONTHS }

    /** What the AI answers. Null means that the text does not say. */
    record Answer(String interviewDate, Integer inAmount, Unit inUnit, Map<DayOfWeek, Integer> minutes,
            List<String> weakTopics) {}

    /** minutes has all seven days, or is null when no usable study time was found. targetDate is null likewise. */
    public record Draft(LocalDate targetDate, Map<DayOfWeek, Integer> minutes, List<String> weakTopics) {}

    private static final String SCHEMA = """
            {"type": "object", "additionalProperties": false,
             "required": ["interviewDate", "inAmount", "inUnit", "minutes", "weakTopics"],
             "properties": {
               "interviewDate": {"type": ["string", "null"]},
               "inAmount": {"type": ["integer", "null"]},
               "inUnit": {"type": ["string", "null"], "enum": ["DAYS", "WEEKS", "MONTHS", null]},
               "minutes": {"type": "object", "additionalProperties": false,
                 "required": ["MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY"],
                 "properties": {
                   "MONDAY": {"type": ["integer", "null"]}, "TUESDAY": {"type": ["integer", "null"]},
                   "WEDNESDAY": {"type": ["integer", "null"]}, "THURSDAY": {"type": ["integer", "null"]},
                   "FRIDAY": {"type": ["integer", "null"]}, "SATURDAY": {"type": ["integer", "null"]},
                   "SUNDAY": {"type": ["integer", "null"]}}},
               "weakTopics": {"type": "array", "items": {"type": "string"}}}}""";

    private final AiService ai;
    private final CatalogService catalog;

    public GoalReader(AiService ai, CatalogService catalog) {
        this.ai = ai;
        this.catalog = catalog;
    }

    /** today is the candidate's own date, because their time zone is not known before the goal is saved. */
    public Draft read(UUID userId, String text, LocalDate today) {
        Map<String, String> topics = catalog.activeTopics().stream()
                .collect(Collectors.toMap(Topic::getId, Topic::getName));
        Answer answer = ai.ask(userId, AiFeature.GOAL,
                Map.of("text", text, "today", today + " " + today.getDayOfWeek(), "topics", topics), SCHEMA, Answer.class);
        return new Draft(targetDate(answer, today), week(answer.minutes()), known(answer.weakTopics(), topics.keySet()));
    }

    /** Null unless the date lies between today and the longest plan. */
    private static LocalDate targetDate(Answer answer, LocalDate today) {
        LocalDate date;
        try {
            if (answer.interviewDate() != null) {
                date = LocalDate.parse(answer.interviewDate());
            } else if (answer.inAmount() != null && answer.inUnit() != null) {
                date = today.plus(answer.inAmount(), ChronoUnit.valueOf(answer.inUnit().name()));
            } else {
                return null;
            }
        } catch (DateTimeException e) {
            return null;
        }
        return date.isBefore(today) || date.isAfter(today.plusDays(LONGEST_DAYS)) ? null : date;
    }

    /** A day the text leaves out is a day off once it names another one. One impossible day makes the rest doubtful too. */
    private static Map<DayOfWeek, Integer> week(Map<DayOfWeek, Integer> found) {
        if (found == null) {
            return null;
        }
        Map<DayOfWeek, Integer> week = new EnumMap<>(DayOfWeek.class);
        for (DayOfWeek day : DayOfWeek.values()) {
            Integer minutes = Objects.requireNonNullElse(found.get(day), 0);
            if (minutes < 0 || minutes > LONGEST_DAY_MINUTES) {
                return null;
            }
            week.put(day, minutes);
        }
        return week.values().stream().allMatch(minutes -> minutes == 0) ? null : week;
    }

    private static List<String> known(List<String> found, Set<String> topics) {
        return found == null ? List.of() : found.stream().filter(topics::contains).distinct().sorted().toList();
    }
}
