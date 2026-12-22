package com.preppilot.ai.domain;

public class AiUnavailableException extends RuntimeException {
    public AiUnavailableException(Throwable cause) {
        super("The AI provider did not answer", cause);
    }
}
