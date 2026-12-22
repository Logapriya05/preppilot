package com.preppilot.planning.infrastructure;

import com.preppilot.planning.domain.Plan;
import com.preppilot.planning.domain.PlanStatus;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlanRepository extends JpaRepository<Plan, UUID> {
    Optional<Plan> findByUserIdAndStatus(UUID userId, PlanStatus status);

    Optional<Plan> findByIdAndUserId(UUID id, UUID userId);
}
