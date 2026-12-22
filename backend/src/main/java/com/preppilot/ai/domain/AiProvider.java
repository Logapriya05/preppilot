package com.preppilot.ai.domain;

/** A language model somewhere else. The rest of the app does not know which one. */
public interface AiProvider {
    /** @throws AiUnavailableException if no answer came back */
    AiReply ask(AiPrompt prompt);

    /** Vendor name for the usage records. */
    String name();

    String model();
}
