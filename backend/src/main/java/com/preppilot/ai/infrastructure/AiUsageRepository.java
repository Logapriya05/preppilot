package com.preppilot.ai.infrastructure;

import com.preppilot.ai.domain.AiUsage;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AiUsageRepository extends JpaRepository<AiUsage, UUID> {
    @Query("select coalesce(sum(u.estimatedCostMicros), 0) from AiUsage u where u.createdAt >= :since")
    long costMicrosSince(Instant since);
}
