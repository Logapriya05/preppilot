package com.preppilot.identity.application;

public interface ResetMailer {
    /** False when no mail server is set up. */
    boolean isOn();

    void send(String email, String token);
}
