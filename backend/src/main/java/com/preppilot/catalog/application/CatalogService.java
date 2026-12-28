package com.preppilot.catalog.application;

import com.preppilot.catalog.domain.Difficulty;
import com.preppilot.catalog.domain.Priority;
import com.preppilot.catalog.domain.Question;
import com.preppilot.catalog.domain.QuestionStatus;
import com.preppilot.catalog.domain.Topic;
import com.preppilot.catalog.infrastructure.QuestionRepository;
import com.preppilot.catalog.infrastructure.TopicRepository;
import com.preppilot.shared.error.ApiException;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reads the catalogue. Everything here shows only live content unless a status is asked for. */
@Service
@Transactional(readOnly = true)
public class CatalogService {
    /** A null field does not filter. */
    public record QuestionFilter(QuestionStatus status, String topicId, Difficulty difficulty,
            Priority priority, String search,
            LocalDate checkedBefore) {}

    private final TopicRepository topics;
    private final QuestionRepository questions;

    public CatalogService(TopicRepository topics, QuestionRepository questions) {
        this.topics = topics;
        this.questions = questions;
    }

    public List<Topic> allTopics() {
        return topics.findAllByOrderByPositionAscIdAsc();
    }

    public List<Topic> activeTopics() {
        return allTopics().stream().filter(Topic::isActive).toList();
    }

    public Topic activeTopic(String id) {
        return topics.findById(id).filter(Topic::isActive).orElseThrow(() -> notFound("That topic does not exist."));
    }

    public List<Question> activeQuestions(Priority priority) {
        return questions.findByStatusAndPriorityOrderById(QuestionStatus.ACTIVE, priority);
    }

    /** How many active questions each topic has, of every priority. */
    public Map<String, Long> questionCounts() {
        return questions.countByTopic().stream()
                .collect(Collectors.toMap(QuestionRepository.TopicCount::topicId, QuestionRepository.TopicCount::questions));
    }

    /** Includes inactive topics, because old plans still show them. */
    public Map<String, String> topicNames() {
        return topics.findAll().stream().collect(Collectors.toMap(Topic::getId, Topic::getName));
    }

    /** In any status, because old plans still show archived questions. */
    public List<Question> questionsById(Collection<String> ids) {
        return questions.findAllById(ids);
    }

    /** Archived questions stay readable, because old plans and attempts point to them. */
    public Question publishedQuestion(String id) {
        Question question = question(id);
        if (question.getStatus() == QuestionStatus.DRAFT) {
            throw noQuestion();
        }
        return question;
    }

    /** In any status, for editors. */
    public Question question(String id) {
        return questions.findById(id).orElseThrow(CatalogService::noQuestion);
    }

    public Page<Question> questions(QuestionFilter filter, int page, int size) {
        Specification<Question> matches = Specification.unrestricted();
        if (filter.status() != null) {
            matches = matches.and((q, query, cb) -> cb.equal(q.get("status"), filter.status()));
        }
        if (filter.topicId() != null) {
            matches = matches.and((q, query, cb) -> cb.isMember(filter.topicId(), q.get("topicIds")));
        }
        if (filter.difficulty() != null) {
            matches = matches.and((q, query, cb) -> cb.equal(q.get("difficulty"), filter.difficulty()));
        }
        if (filter.priority() != null) {
            matches = matches.and((q, query, cb) -> cb.equal(q.get("priority"), filter.priority()));
        }
        String words = filter.search() == null ? "" : Question.normalizeTitle(filter.search());
        if (!words.isEmpty()) {
            matches = matches.and((q, query, cb) -> cb.like(q.get("normalizedTitle"), "%" + words + "%"));
        }
        Sort sort = Sort.by("title", "id");
        if (filter.checkedBefore() != null) {
            matches = matches.and((q, query, cb) -> cb.lessThan(q.get("verifiedOn"), filter.checkedBefore()));
            sort = Sort.by("verifiedOn", "id");
        }
        return questions.findAll(matches, PageRequest.of(page, size, sort));
    }

    private static ApiException noQuestion() {
        return notFound("That question does not exist.");
    }

    private static ApiException notFound(String message) {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", message);
    }
}
