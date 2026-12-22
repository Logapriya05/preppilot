package com.preppilot.scheduler.algorithm;

/**
 * Every tunable number, under one version. The weights are judgement calls, not measured results. Change the version
 * whenever a number or the algorithm changes, because saved plans name it.
 */
public record Policy(
        String version,
        double weakness,
        double relevance,
        double prerequisite,
        double deadline,
        double fit,
        double focus,
        double repetition,
        double spareShare,
        double revisionShare,
        double revisionTolerance,
        int minimumLearnMinutes,
        int overdueDays,
        int testMinutes,
        int testEveryDays,
        int questionsBeforeTest) {

    public static final Policy V1 = new Policy("scheduler-v1",
            0.25, 0.10, 0.15, 0.15, 0.15, 0.20, 0.30,
            0.10, 0.50, 0.10, 15, 3, 45, 14, 5);
}
