package com.preppilot.scheduler.model;

/** How fast difficulty rises with each question solved in a topic, in levels per question. */
public enum Pace {
    GENTLE(0.35),
    BALANCED(0.5),
    STRETCH(0.8);

    private final double levelsPerQuestion;

    Pace(double levelsPerQuestion) {
        this.levelsPerQuestion = levelsPerQuestion;
    }

    public double levelsPerQuestion() {
        return levelsPerQuestion;
    }
}
