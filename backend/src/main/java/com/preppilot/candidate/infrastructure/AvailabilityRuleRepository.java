package com.preppilot.candidate.infrastructure;

import com.preppilot.candidate.domain.AvailabilityRule;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AvailabilityRuleRepository extends JpaRepository<AvailabilityRule, AvailabilityRule.Id> {
    List<AvailabilityRule> findByIdUserId(UUID userId);
}
