package com.preppilot.catalog.application;

import com.preppilot.catalog.domain.Question;
import com.preppilot.catalog.domain.QuestionContent;
import com.preppilot.catalog.domain.QuestionStatus;
import com.preppilot.catalog.domain.Topic;
import com.preppilot.catalog.infrastructure.QuestionRepository;
import com.preppilot.catalog.infrastructure.TopicRepository;
import com.preppilot.scheduler.algorithm.TopicGraph;
import com.preppilot.shared.audit.AuditAction;
import com.preppilot.shared.audit.AuditLog;
import com.preppilot.shared.error.ApiException;
import java.time.Clock;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Changes the catalogue. The URL rules in SecurityConfig allow only admins to reach it. */
@Service
@Transactional
public class CatalogAdminService {
    public record NewQuestion(String id, QuestionContent content, QuestionStatus status) {}

    /** Null prerequisites stay as they are. */
    public record TopicDetails(String parentId, String name, String description, int learnMinutes, int position,
            boolean active, Set<String> prerequisites) {}

    private final TopicRepository topics;
    private final QuestionRepository questions;
    private final AuditLog audit;
    private final Clock clock;

    public CatalogAdminService(TopicRepository topics, QuestionRepository questions, AuditLog audit, Clock clock) {
        this.topics = topics;
        this.questions = questions;
        this.audit = audit;
        this.clock = clock;
    }

    public Topic createTopic(String id, TopicDetails details, UUID editor) {
        audit.record(editor, AuditAction.TOPIC_SAVED, id);
        if (topics.existsById(id)) {
            throw conflict("ID_TAKEN", "A topic with this ID already exists.");
        }
        Topic created = describe(new Topic(id), details);
        return details.prerequisites() == null ? created : replacePrerequisites(id, details.prerequisites());
    }

    public Topic updateTopic(String id, TopicDetails details, UUID editor) {
        audit.record(editor, AuditAction.TOPIC_SAVED, id);
        // First, because it takes the lock that keeps two edits from forming a cycle together.
        Topic topic = details.prerequisites() == null ? topics.findById(id).orElseThrow(CatalogAdminService::noTopic)
                : replacePrerequisites(id, details.prerequisites());
        return describe(topic, details);
    }

    private Topic describe(Topic topic, TopicDetails details) {
        if (details.parentId() != null) {
            requireParentWithoutLoop(topic.getId(), details.parentId());
        }
        topic.describe(details.parentId(), details.name(), details.description(), details.learnMinutes(),
                details.position(), details.active());
        return topics.saveAndFlush(topic);
    }

    private void requireParentWithoutLoop(String topicId, String parentId) {
        for (String id = parentId; id != null; id = requireTopic(id).getParentId()) {
            if (id.equals(topicId)) {
                throw invalid("PARENT_LOOP", "A topic cannot sit under itself.");
            }
        }
    }

    public Topic setPrerequisites(String id, Set<String> prerequisiteIds, UUID editor) {
        audit.record(editor, AuditAction.TOPIC_SAVED, id);
        return replacePrerequisites(id, prerequisiteIds);
    }

    private Topic replacePrerequisites(String id, Set<String> prerequisiteIds) {
        List<Topic> all = topics.lockAll();
        Map<String, Set<String>> graph = new HashMap<>();
        all.forEach(topic -> graph.put(topic.getId(), topic.getPrerequisites()));
        requireTopics(prerequisiteIds, graph.keySet());
        Topic changed = all.stream().filter(topic -> topic.getId().equals(id)).findFirst()
                .orElseThrow(CatalogAdminService::noTopic);
        graph.put(id, prerequisiteIds);
        try {
            TopicGraph.order(graph);
        } catch (TopicGraph.CycleException e) {
            throw invalid("PREREQUISITE_CYCLE", "These topics would depend on each other: "
                    + String.join(", ", e.topics()) + ".");
        }
        changed.replacePrerequisites(prerequisiteIds);
        return changed;
    }

    public Question createQuestion(NewQuestion created, UUID editor) {
        if (questions.existsById(created.id())) {
            throw conflict("ID_TAKEN", "A question with the ID " + created.id() + " already exists.");
        }
        return save(new Question(created.id()), created.content(), created.status(), editor);
    }

    /** A null version skips the check for changes made since the editor opened the question. */
    public Question updateQuestion(String id, Integer version, QuestionContent content, QuestionStatus status,
            UUID editor) {
        Question question = requireQuestion(id);
        if (version != null && version != question.getContentVersion()) {
            throw conflict("EDITED_MEANWHILE",
                    "Someone else changed this question after you opened it. Reload the page to see their version.");
        }
        return save(question, content, status, editor);
    }

    /** Adds every question or none of them. */
    public int importQuestions(List<NewQuestion> batch, UUID editor) {
        batch.forEach(created -> createQuestion(created, editor));
        return batch.size();
    }

    /** Hides a question from new plans. It is never deleted, because plans and attempts refer to it. */
    public Question archive(String id, UUID editor) {
        Question question = requireQuestion(id);
        question.moveTo(QuestionStatus.ARCHIVED, editor, clock.instant());
        audit.record(editor, AuditAction.QUESTION_ARCHIVED, id);
        return question;
    }

    private Question save(Question question, QuestionContent content, QuestionStatus status, UUID editor) {
        if (new HashSet<>(content.topicIds()).size() < content.topicIds().size()) {
            throw invalid("TOPIC_REPEATED", "List each topic once.");
        }
        content.topicIds().forEach(this::requireTopic);
        if (status != QuestionStatus.ARCHIVED) {
            List<String> duplicates = questions.findDuplicates(
                    question.getId(), Question.normalizeTitle(content.title()), content.sourceUrl());
            if (!duplicates.isEmpty()) {
                throw conflict("LIKELY_DUPLICATE",
                        "This has the same title or source as " + String.join(", ", duplicates) + ".");
            }
        }
        requireNoLoop(question.getId(), content.prerequisiteQuestionId());
        question.edit(content, editor, clock.instant());
        question.moveTo(status, editor, clock.instant());
        audit.record(editor, AuditAction.QUESTION_SAVED, question.getId());
        return questions.saveAndFlush(question);
    }

    private void requireNoLoop(String questionId, String prerequisiteId) {
        for (String id = prerequisiteId; id != null; ) {
            if (id.equals(questionId)) {
                throw invalid("PREREQUISITE_CYCLE", "These questions would depend on each other.");
            }
            String missing = id;
            id = questions.findById(id).orElseThrow(() ->
                    invalid("UNKNOWN_QUESTION", "There is no question with the ID " + missing + "."))
                    .content().prerequisiteQuestionId();
        }
    }

    private Topic requireTopic(String id) {
        return topics.findById(id).orElseThrow(
                () -> invalid("UNKNOWN_TOPIC", "There is no topic with the ID " + id + "."));
    }

    private static void requireTopics(Set<String> ids, Set<String> known) {
        for (String id : ids) {
            if (!known.contains(id)) {
                throw invalid("UNKNOWN_TOPIC", "There is no topic with the ID " + id + ".");
            }
        }
    }

    private Question requireQuestion(String id) {
        return questions.findById(id).orElseThrow(
                () -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "That question does not exist."));
    }

    private static ApiException noTopic() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "That topic does not exist.");
    }

    private static ApiException invalid(String code, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, code, message);
    }

    private static ApiException conflict(String code, String message) {
        return new ApiException(HttpStatus.CONFLICT, code, message);
    }
}
