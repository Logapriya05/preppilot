package com.preppilot.planning.infrastructure;

import com.preppilot.planning.domain.Plan;
import com.preppilot.planning.domain.PlanStatus;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface PlanRepository extends JpaRepository<Plan, UUID> {
    Optional<Plan> findByUserIdAndStatus(UUID userId, PlanStatus status);

    Optional<Plan> findByIdAndUserId(UUID id, UUID userId);

    /** Waits for other changes to the same plan to finish. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Plan p where p.id = :id and p.userId = :userId")
    Optional<Plan> lock(UUID id, UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Plan p where p.userId = :userId and p.status = com.preppilot.planning.domain.PlanStatus.ACTIVE")
    Optional<Plan> lockActive(UUID userId);
}
