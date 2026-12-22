package com.preppilot.scheduler.algorithm;

/**
 * Every tunable number, under one version. The weights are judgement calls, not measured results. Change the version
 * whenever a number or the algorithm changes, because saved plans name it.
 *
 * @param repairMoves the most revisions the repair pass may move; 0 switches it off
 * @param repairGain minutes that a move must take off the difference between two days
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
        int questionsBeforeTest,
        int repairMoves,
        int repairGain) {

    /** Kept so that a plan saved under it can be worked out again. */
    public static final Policy V1 = new Policy("scheduler-v1",
            0.25, 0.10, 0.15, 0.15, 0.15, 0.20, 0.30,
            0.10, 0.50, 0.10, 15, 3, 45, 14, 5, 0, 0);

    /** Adds the repair pass. */
    public static final Policy V2 = new Policy("scheduler-v2",
            0.25, 0.10, 0.15, 0.15, 0.15, 0.20, 0.30,
            0.10, 0.50, 0.10, 15, 3, 45, 14, 5, 60, 20);

    /** What new plans use. */
    public static final Policy CURRENT = V2;
}
