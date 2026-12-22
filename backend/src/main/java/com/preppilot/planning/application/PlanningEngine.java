package com.preppilot.planning.application;

import com.preppilot.scheduler.algorithm.Policy;
import com.preppilot.scheduler.algorithm.Scheduler;
import com.preppilot.scheduler.model.PlanningInput;
import com.preppilot.scheduler.model.Schedule;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;

/** Runs the scheduler with the current policy and measures how long it takes. */
@Component
public class PlanningEngine {
    private final Scheduler scheduler = new Scheduler(Policy.CURRENT);
    private final MeterRegistry meters;

    public PlanningEngine(MeterRegistry meters) {
        this.meters = meters;
    }

    public Schedule plan(PlanningInput input) {
        Timer.Sample timing = Timer.start(meters);
        Schedule schedule = scheduler.plan(input);
        timing.stop(Timer.builder("preppilot.scheduler").description("Time to work out one schedule")
                .tag("feasibility", schedule.feasibility().name()).publishPercentiles(0.5, 0.95).register(meters));
        return schedule;
    }
}
