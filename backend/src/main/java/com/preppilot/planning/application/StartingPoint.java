package com.preppilot.planning.application;

import com.preppilot.planning.domain.PlanSnapshot;
import java.util.UUID;

/** Everything a new plan starts from, with the results recorded so far. The adaptation module knows how to read those. */
public interface StartingPoint {
    PlanSnapshot forNewPlan(UUID userId);
}
