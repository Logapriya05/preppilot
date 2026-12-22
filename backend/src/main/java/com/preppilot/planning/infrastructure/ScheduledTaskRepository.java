package com.preppilot.planning.infrastructure;

import com.preppilot.planning.domain.ScheduledTask;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ScheduledTaskRepository extends JpaRepository<ScheduledTask, UUID> {
    List<ScheduledTask> findByPlanVersionIdOrderByDateAscSequenceAsc(UUID planVersionId);

    /** Finds a task only for its owner, and only in the active version of the active plan. */
    @Query("""
            select t from ScheduledTask t, PlanVersion v, Plan p
            where t.id = :taskId and v.id = t.planVersionId and p.id = v.planId and p.userId = :userId
              and v.status = com.preppilot.planning.domain.VersionStatus.ACTIVE
              and p.status = com.preppilot.planning.domain.PlanStatus.ACTIVE""")
    Optional<ScheduledTask> findEditable(UUID taskId, UUID userId);
}
