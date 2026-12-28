package com.preppilot.catalog.infrastructure;

import com.preppilot.catalog.domain.Priority;
import com.preppilot.catalog.domain.Question;
import com.preppilot.catalog.domain.QuestionStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface QuestionRepository extends JpaRepository<Question, String>, JpaSpecificationExecutor<Question> {
    record TopicCount(String topicId, long questions) {}

    List<Question> findByStatusAndPriorityOrderById(QuestionStatus status, Priority priority);

    @Query("""
            select new com.preppilot.catalog.infrastructure.QuestionRepository$TopicCount(topic, count(q))
            from Question q join q.topicIds topic
            where q.status = com.preppilot.catalog.domain.QuestionStatus.ACTIVE group by topic""")
    List<TopicCount> countByTopic();

    /** Other live questions with this title or source address. */
    @Query("""
            select q.id from Question q
            where q.id <> :id and q.status <> com.preppilot.catalog.domain.QuestionStatus.ARCHIVED
              and (q.normalizedTitle = :title or (:url is not null and q.sourceUrl = :url))""")
    List<String> findDuplicates(String id, String title, String url);
}
