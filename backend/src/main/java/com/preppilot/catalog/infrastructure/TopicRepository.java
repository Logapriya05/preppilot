package com.preppilot.catalog.infrastructure;

import com.preppilot.catalog.domain.Topic;
import jakarta.persistence.LockModeType;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface TopicRepository extends JpaRepository<Topic, String> {
    List<Topic> findAllByOrderByPositionAscIdAsc();

    /** Prerequisite edits wait for each other here, so two of them cannot form a cycle together. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Topic t order by t.id")
    List<Topic> lockAll();
}
