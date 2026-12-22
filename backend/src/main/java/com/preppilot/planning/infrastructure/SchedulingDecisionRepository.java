package com.preppilot.planning.infrastructure;

import com.preppilot.planning.domain.SchedulingDecision;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SchedulingDecisionRepository extends JpaRepository<SchedulingDecision, UUID> {}
