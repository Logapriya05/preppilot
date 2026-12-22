package com.preppilot.planning.infrastructure;

import com.preppilot.planning.domain.PlanVersion;
import com.preppilot.planning.domain.VersionStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlanVersionRepository extends JpaRepository<PlanVersion, UUID> {
    Optional<PlanVersion> findByPlanIdAndStatus(UUID planId, VersionStatus status);

    Optional<PlanVersion> findByPlanIdAndVersionNumber(UUID planId, int versionNumber);

    List<PlanVersion> findByPlanIdOrderByVersionNumberDesc(UUID planId);
}
