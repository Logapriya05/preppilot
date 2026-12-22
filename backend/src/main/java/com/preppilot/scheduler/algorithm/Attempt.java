package com.preppilot.scheduler.algorithm;

import com.preppilot.scheduler.model.Finding;
import com.preppilot.scheduler.model.Finding.Code;
import com.preppilot.scheduler.model.PinnedTask;
import com.preppilot.scheduler.model.PlannedTask;
import com.preppilot.scheduler.model.PlanningInput;
import com.preppilot.scheduler.model.QuestionInput;
import com.preppilot.scheduler.model.ReasonCode;
import com.preppilot.scheduler.model.RevisionDue;
import com.preppilot.scheduler.model.TaskType;
import com.preppilot.scheduler.model.TopicInput;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/** One walk through the days, filling each in turn. Used once and then read. */
final class Attempt {
    enum Mode {
        EVEN_PACE,
        REQUIRED_FIRST,
        REQUIRED_FIRST_NO_SPARE
    }

    /** gap is the position in the revision gaps of the revision after this one. */
    private record Revision(LocalDate due, String questionId, String topicId, int minutes, int nextGap) {}

    private record Candidate(
            TaskType type, String topicId, QuestionInput question, int minutes, boolean required, boolean forPin,
            double priority, Map<String, Double> score) {
        String key() {
            return topicId + "/" + (question == null ? "" : question.id());
        }
    }

    private static final Comparator<Candidate> BEST_FIRST = Comparator
            .comparing((Candidate candidate) -> !candidate.forPin())
            .thenComparing(Comparator.comparingDouble(Candidate::priority).reversed())
            .thenComparing(Candidate::key);

    private final PlanningInput input;
    private final TopicIndex topics;
    private final Policy policy;
    private final Mode mode;

    private final List<PlannedTask> tasks = new ArrayList<>();
    private final Map<String, Integer> learnLeft = new HashMap<>();
    private final Map<String, Integer> planned = new HashMap<>();
    private final Set<String> usedQuestions;
    private final Set<String> pinnedQuestions = new HashSet<>();
    private final TreeSet<Revision> revisions = new TreeSet<>(Comparator
            .comparing(Revision::due).thenComparing(Revision::questionId).thenComparing(Revision::nextGap));
    private final Map<LocalDate, List<PinnedTask>> pins = new TreeMap<>();
    private final Set<String> neededForPins = new HashSet<>();
    private final List<Finding> pinConflicts = new ArrayList<>();

    private String currentTopic;
    private int questionsPlanned;
    private int revisionsPlanned;
    private int testsWanted;
    private int testsPlanned;
    private LocalDate nextTest;
    private double budget;
    private long used;

    // The day being filled.
    private LocalDate day;
    private int room;
    private int sequence;
    private int questionsToday;
    private int hardToday;

    Attempt(PlanningInput input, TopicIndex topics, Policy policy, Mode mode) {
        this.input = input;
        this.topics = topics;
        this.policy = policy;
        this.mode = mode;
        this.usedQuestions = new HashSet<>(input.usedQuestions());
        for (String id : topics.order()) {
            learnLeft.put(id, topics.learnMinutes(id));
        }
        for (PinnedTask pin : input.pinned()) {
            pins.computeIfAbsent(pin.date(), date -> new ArrayList<>()).add(pin);
            if (pin.type() == TaskType.PRACTICE) {
                pinnedQuestions.add(pin.questionId());
            }
        }
        for (RevisionDue due : input.revisionsDue()) {
            // The revision service plans what follows a real revision, so there is no next gap here.
            revisions.add(new Revision(
                    due.due(), due.questionId(), due.topicId(), due.minutes(), input.revisionGaps().size()));
        }
        nextTest = input.earlier().nextTest() != null
                ? input.earlier().nextTest() : input.from().plusDays(policy.testEveryDays() - 1L);
        questionsPlanned = usedQuestions.size();
    }

    void run() {
        double share = budgetShare();
        for (LocalDate date = input.from(); !date.isAfter(input.to()); date = date.plusDays(1)) {
            startDay(date);
            budget += usable(date) * share;
            if (mode == Mode.EVEN_PACE) {
                placeRevisions((int) (usable(date) * policy.revisionShare()));
                placeTest();
                placeNewWork(false);
            } else {
                placeNewWork(true);
                if (requiredLeft().isEmpty()) {
                    placeRevisions(room);
                    placeTest();
                    placeNewWork(false);
                }
            }
            placePins();
            day = null;
        }
        while (input.assessments() && !nextTest.isAfter(input.to())) {
            testsWanted++;
            nextTest = nextTest.plusDays(policy.testEveryDays());
        }
    }

    private int usable(LocalDate date) {
        int minutes = input.minutesOn(date);
        return mode == Mode.REQUIRED_FIRST_NO_SPARE ? minutes : (int) (minutes * (1 - policy.spareShare()));
    }

    /** The part of each day to fill so that the work ends near the deadline instead of piling up at the start. */
    private double budgetShare() {
        if (mode != Mode.EVEN_PACE) {
            return 1;
        }
        long time = input.from().datesUntil(input.to().plusDays(1)).mapToLong(this::usable).sum();
        long demand = topics.wantedMinutes();
        for (String id : topics.order()) {
            for (QuestionInput question : topics.available(id)) {
                demand += (long) question.reviewMinutes() * input.revisionGaps().size();
            }
        }
        long days = ChronoUnit.DAYS.between(input.from(), input.to()) + 1;
        demand += input.assessments() ? days / policy.testEveryDays() * policy.testMinutes() : 0;
        // Aim to finish with a tenth of the time left, which leaves space for the last revisions.
        return time == 0 ? 1 : Math.min(1, demand / (time * 0.9));
    }

    private void startDay(LocalDate date) {
        day = date;
        sequence = 0;
        List<PinnedTask> today = pins.getOrDefault(date, List.of());
        int reserved = today.stream().mapToInt(PinnedTask::minutes).sum();
        // Pinned work may use the day's spare time, other work may not.
        room = Math.max(0, Math.min(usable(date), input.minutesOn(date) - reserved));
        questionsToday = (int) today.stream().filter(pin -> pin.type() == TaskType.PRACTICE).count();
        hardToday = (int) today.stream()
                .filter(pin -> pin.type() == TaskType.PRACTICE && TopicIndex.isHard(topics.question(pin.questionId())))
                .count();
        if (date.equals(input.from())) {
            questionsToday += input.earlier().questionsToday();
            hardToday += input.earlier().hardToday();
        }
        neededForPins.clear();
        pins.forEach((pinDate, list) -> {
            if (!pinDate.isBefore(date)) {
                for (PinnedTask pin : list) {
                    if (pin.type() == TaskType.PRACTICE || pin.type() == TaskType.LEARN) {
                        neededForPins.addAll(topics.ancestors(pin.topicId()));
                    }
                    if (pin.type() == TaskType.PRACTICE && topics.question(pin.questionId()) != null) {
                        for (String tag : topics.question(pin.questionId()).topicIds()) {
                            neededForPins.add(tag);
                            neededForPins.addAll(topics.ancestors(tag));
                        }
                    }
                }
            }
        });
    }

    private void placeRevisions(int limit) {
        int left = Math.min(limit, room);
        for (Revision revision : List.copyOf(revisions)) {
            if (revision.due().isAfter(day)) {
                return;
            }
            if (revision.minutes() > left) {
                continue;
            }
            revisions.remove(revision);
            left -= revision.minutes();
            long late = ChronoUnit.DAYS.between(revision.due(), day);
            Map<String, Double> score = new TreeMap<>();
            score.put("revision", Math.min(1, (late + 1) / 7.0));
            place(TaskType.REVISION, revision.topicId(), revision.questionId(), revision.minutes(), false,
                    List.of(late >= policy.overdueDays() ? ReasonCode.REVISION_OVERDUE : ReasonCode.REVISION_DUE),
                    score);
            revisionsPlanned++;
            scheduleRevision(revision.questionId(), revision.topicId(), revision.minutes(), revision.nextGap());
        }
    }

    private void scheduleRevision(String questionId, String topicId, int minutes, int gap) {
        List<Integer> gaps = input.revisionGaps();
        if (gap < gaps.size()) {
            int wait = gap == 0 ? gaps.get(0) : gaps.get(gap) - gaps.get(gap - 1);
            LocalDate due = day.plusDays(wait);
            if (!due.isAfter(input.to())) {
                revisions.add(new Revision(due, questionId, topicId, minutes, gap + 1));
            }
        }
    }

    private void placeTest() {
        if (!input.assessments() || day.isBefore(nextTest) || questionsPlanned < policy.questionsBeforeTest()
                || room < policy.testMinutes()) {
            return;
        }
        place(TaskType.ASSESSMENT, null, null, policy.testMinutes(), false, List.of(ReasonCode.REGULAR_TEST), Map.of());
        testsWanted++;
        testsPlanned++;
        nextTest = day.plusDays(policy.testEveryDays());
    }

    private void placeNewWork(boolean requiredOnly) {
        while (room > 0) {
            boolean behind = used < budget;
            Candidate best = candidates().stream()
                    .filter(candidate -> !requiredOnly || candidate.required() || candidate.forPin())
                    // Ahead of the pace, only work that a pinned task is waiting for goes in.
                    .filter(candidate -> behind || candidate.forPin())
                    .min(BEST_FIRST)
                    .orElse(null);
            if (best == null) {
                return;
            }
            place(best.type(), best.topicId(), best.question() == null ? null : best.question().id(), best.minutes(),
                    false, reasons(best), best.score());
            apply(best.type(), best.topicId(), best.question(), best.minutes());
        }
    }

    /** Records what a learning or practice task changes, whether it was chosen or pinned. */
    private void apply(TaskType type, String topicId, QuestionInput question, int minutes) {
        if (type == TaskType.LEARN) {
            learnLeft.merge(topicId, -minutes, (left, done) -> Math.max(0, left + done));
            currentTopic = topicId;
        } else if (type == TaskType.PRACTICE) {
            usedQuestions.add(question.id());
            planned.merge(topicId, 1, Integer::sum);
            questionsPlanned++;
            currentTopic = topicId;
            scheduleRevision(question.id(), topicId, question.reviewMinutes(), 0);
        }
    }

    private List<Candidate> candidates() {
        List<Candidate> result = new ArrayList<>();
        for (String id : topics.order()) {
            if (topics.topic(id).completed() || !isOpen(id)) {
                continue;
            }
            int learn = learnLeft.get(id);
            if (learn > 0) {
                int part = Math.min(learn, room);
                if (part >= Math.min(learn, policy.minimumLearnMinutes())) {
                    // Never leave a scrap too small to be worth a task of its own.
                    int rest = learn - part;
                    if (rest > 0 && rest < policy.minimumLearnMinutes()
                            && part - (policy.minimumLearnMinutes() - rest) >= policy.minimumLearnMinutes()) {
                        part -= policy.minimumLearnMinutes() - rest;
                    }
                    result.add(candidate(TaskType.LEARN, id, null, part, true));
                }
                continue;
            }
            boolean required = planned.getOrDefault(id, 0) < topics.required(id);
            for (QuestionInput question : topics.available(id)) {
                if (usedQuestions.contains(question.id()) || pinnedQuestions.contains(question.id())
                        || question.minutes() > room || questionsToday >= input.maxQuestions()
                        || (TopicIndex.isHard(question) && hardToday >= input.maxHard())
                        || !question.topicIds().stream().allMatch(this::isStarted)) {
                    continue;
                }
                result.add(candidate(TaskType.PRACTICE, id, question, question.minutes(), required));
            }
        }
        return result;
    }

    private Candidate candidate(TaskType type, String topicId, QuestionInput question, int minutes, boolean required) {
        TopicInput topic = topics.topic(topicId);
        int done = planned.getOrDefault(topicId, 0);
        int total = Math.max(1, topics.available(topicId).size());
        Map<String, Double> score = new TreeMap<>();
        score.put("weakness", topic.weakness());
        score.put("relevance", topic.relevance());
        score.put("prerequisite", required ? topics.prerequisiteValue(topicId) : 0);
        score.put("deadline", required ? elapsed() : 0);
        score.put("fit", question == null ? 1 : fit(topic, done, question));
        score.put("focus", topicId.equals(currentTopic) && required ? 1.0 : 0);
        score.put("repetition", Math.min(1, done / (double) total));
        double priority = policy.weakness() * score.get("weakness")
                + policy.relevance() * score.get("relevance")
                + policy.prerequisite() * score.get("prerequisite")
                + policy.deadline() * score.get("deadline")
                + policy.fit() * score.get("fit")
                + policy.focus() * score.get("focus")
                - policy.repetition() * score.get("repetition");
        return new Candidate(type, topicId, question, minutes, required,
                required && neededForPins.contains(topicId), priority, score);
    }

    private double elapsed() {
        double all = ChronoUnit.DAYS.between(input.from(), input.to()) + 1;
        return (ChronoUnit.DAYS.between(input.from(), day) + 1) / all;
    }

    /** 1 when the question is exactly at the level the candidate should have reached in this topic. */
    private double fit(TopicInput topic, int done, QuestionInput question) {
        double start = topic.weakness() < 0.5 ? 1 : 0;
        double target = Math.min(2, start + (topic.practised() + done) * input.pace().levelsPerQuestion());
        return 1 - Math.abs(question.level().ordinal() - target) / 2;
    }

    private List<ReasonCode> reasons(Candidate candidate) {
        List<ReasonCode> reasons = new ArrayList<>();
        if (candidate.score().get("weakness") >= 0.9) {
            reasons.add(ReasonCode.WEAK_TOPIC);
        }
        if (candidate.required() && candidate.score().get("prerequisite") > 0) {
            reasons.add(ReasonCode.UNLOCKS_LATER_TOPICS);
        }
        reasons.add(candidate.required() ? ReasonCode.COVERS_TOPIC : ReasonCode.EXTRA_PRACTICE);
        if (candidate.question() != null && candidate.score().get("fit") >= 0.75) {
            reasons.add(ReasonCode.MATCHES_LEVEL);
        }
        return reasons;
    }

    /** Pinned work goes last in its day, so groundwork placed on the same day comes before it. */
    private void placePins() {
        for (PinnedTask pin : pins.getOrDefault(day, List.of())) {
            QuestionInput question = pin.questionId() == null ? null : topics.question(pin.questionId());
            boolean ready = switch (pin.type()) {
                case LEARN -> isOpen(pin.topicId());
                case PRACTICE -> question != null && isOpen(pin.topicId())
                        && question.topicIds().stream().allMatch(this::isStarted);
                case REVISION -> usedQuestions.contains(pin.questionId());
                case ASSESSMENT -> true;
            };
            if (!ready) {
                pinConflicts.add(new Finding(Code.PINNED_BEFORE_PREREQUISITES, 0, pin.topicId()));
                continue;
            }
            place(pin.type(), pin.topicId(), pin.questionId(), pin.minutes(), true, List.of(ReasonCode.PINNED), Map.of());
            apply(pin.type(), pin.topicId(), question, pin.minutes());
            if (pin.type() == TaskType.REVISION) {
                revisions.removeIf(revision -> revision.questionId().equals(pin.questionId()));
            }
        }
    }

    private void place(TaskType type, String topicId, String questionId, int minutes, boolean pinned,
            List<ReasonCode> reasons, Map<String, Double> score) {
        tasks.add(new PlannedTask(day, sequence++, type, topicId, questionId, minutes, pinned, reasons, score));
        used += minutes;
        if (!pinned) {
            room -= minutes;
            if (type == TaskType.PRACTICE) {
                questionsToday++;
                hardToday += TopicIndex.isHard(topics.question(questionId)) ? 1 : 0;
            }
        }
    }

    /** All prerequisites are covered. */
    private boolean isOpen(String topicId) {
        for (String prerequisite : topics.topic(topicId).prerequisites()) {
            if (topics.topic(prerequisite) != null && !isCovered(prerequisite)) {
                return false;
            }
        }
        return true;
    }

    private boolean isStarted(String topicId) {
        TopicInput topic = topics.topic(topicId);
        return topic.completed() || (learnLeft.get(topicId) == 0 && isOpen(topicId));
    }

    private boolean isCovered(String topicId) {
        return topics.topic(topicId).completed()
                || (learnLeft.get(topicId) == 0 && planned.getOrDefault(topicId, 0) >= topics.required(topicId));
    }

    private List<String> requiredLeft() {
        return topics.order().stream().filter(id -> !isCovered(id)).toList();
    }

    List<PlannedTask> tasks() {
        return List.copyOf(tasks);
    }

    boolean coversEverythingRequired() {
        return requiredLeft().isEmpty();
    }

    List<Finding> pinConflicts() {
        return pinConflicts;
    }

    List<Finding> tradeoffs() {
        List<Finding> findings = new ArrayList<>();
        long left = topics.order().stream()
                .flatMap(id -> topics.available(id).stream())
                .filter(question -> !usedQuestions.contains(question.id()))
                .count();
        if (left > 0) {
            findings.add(new Finding(Code.OPTIONAL_QUESTIONS_LEFT_OUT, left, null));
        }
        // A few revisions fall due in the last days of any plan, so a small share is not worth a warning.
        if (revisions.size() > policy.revisionTolerance() * (revisions.size() + revisionsPlanned)) {
            findings.add(new Finding(Code.REVISIONS_LEFT_OUT, revisions.size(), null));
        }
        if (testsWanted > testsPlanned) {
            findings.add(new Finding(Code.TESTS_LEFT_OUT, testsWanted - testsPlanned, null));
        }
        if (mode == Mode.REQUIRED_FIRST_NO_SPARE) {
            findings.add(new Finding(Code.NO_SPARE_TIME, 0, null));
        }
        return findings;
    }

    /** Why this attempt cannot be used. */
    List<Finding> failures() {
        List<Finding> findings = new ArrayList<>(pinConflicts);
        long missing = 0;
        int shortest = Integer.MAX_VALUE;
        for (String id : requiredLeft()) {
            List<Integer> minutes = topics.available(id).stream()
                    .filter(question -> !usedQuestions.contains(question.id()))
                    .map(QuestionInput::minutes)
                    .sorted()
                    .limit(Math.max(0, topics.required(id) - planned.getOrDefault(id, 0)))
                    .toList();
            missing += learnLeft.get(id) + minutes.stream().mapToInt(Integer::intValue).sum();
            if (isOpen(id) && learnLeft.get(id) == 0 && !minutes.isEmpty()) {
                shortest = Math.min(shortest, minutes.getFirst());
            }
        }
        if (missing > 0) {
            findings.add(new Finding(Code.REQUIRED_WORK_DOES_NOT_FIT, missing, null));
            int longestDay = input.from().datesUntil(input.to().plusDays(1)).mapToInt(this::usable).max().orElse(0);
            if (shortest != Integer.MAX_VALUE && shortest > longestDay) {
                findings.add(new Finding(Code.DAYS_TOO_SHORT, shortest, null));
            }
        }
        return findings;
    }
}
