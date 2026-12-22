package com.preppilot.scheduler;

import com.preppilot.scheduler.algorithm.Policy;
import com.preppilot.scheduler.algorithm.ScheduleValidator;
import com.preppilot.scheduler.algorithm.Scheduler;
import com.preppilot.scheduler.model.PlanningInput;
import com.preppilot.scheduler.model.Schedule;
import java.lang.management.ManagementFactory;
import java.util.Arrays;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/**
 * Measures the scheduler. Not part of the normal tests, because timings depend on the machine:
 * ./mvnw test -Dtest=SchedulerBenchmark -Dbenchmark=true
 */
@EnabledIfSystemProperty(named = "benchmark", matches = "true")
class SchedulerBenchmark {
    private static final int WARM_UP = 300;
    private static final int RUNS = 500;

    @Test
    void measure() {
        System.out.println("| Days | Topics | Questions | Tasks | p50 ms | p95 ms | Memory per run, MB | Broken constraints |");
        System.out.println("| --- | --- | --- | --- | --- | --- | --- | --- |");
        measure(30, 13, 5);
        measure(50, 13, 5);
        measure(90, 13, 5);
        measure(180, 13, 5);
        measure(180, 40, 25);
    }

    private static void measure(int days, int topics, int questionsPerTopic) {
        Plans plans = new Plans().hours(120, 240).days(days);
        for (int i = 0; i < topics; i++) {
            // Every third topic starts a new chain of prerequisites.
            plans.topics.add(Plans.topic("t" + i + "-", i % 3 == 0 ? Set.of() : Set.of("t" + (i - 1) + "-"), 0.7));
            plans.questionsFor("t" + i + "-", questionsPerTopic);
        }
        PlanningInput input = plans.input();
        Scheduler scheduler = new Scheduler(Policy.CURRENT);
        for (int i = 0; i < WARM_UP; i++) {
            scheduler.plan(input);
        }
        var threads = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        long allocated = threads.getCurrentThreadAllocatedBytes();
        long[] nanos = new long[RUNS];
        Schedule schedule = null;
        for (int i = 0; i < RUNS; i++) {
            long start = System.nanoTime();
            schedule = scheduler.plan(input);
            nanos[i] = System.nanoTime() - start;
        }
        double megabytes = (threads.getCurrentThreadAllocatedBytes() - allocated) / 1e6 / RUNS;
        Arrays.sort(nanos);
        System.out.printf("| %d | %d | %d | %d | %.2f | %.2f | %.1f | %d |%n", days, topics, topics * questionsPerTopic,
                schedule.tasks().size(), nanos[RUNS / 2] / 1e6, nanos[RUNS * 95 / 100] / 1e6, megabytes,
                ScheduleValidator.check(input, schedule.tasks()).size());
    }
}
