package com.preppilot.ai.domain;

public record AiReply(String text, Ending ending, int inputTokens, int outputTokens) {
    /** OTHER covers a cut-off answer and one that does not follow the schema. */
    public enum Ending { COMPLETE, REFUSED, OTHER }
}
