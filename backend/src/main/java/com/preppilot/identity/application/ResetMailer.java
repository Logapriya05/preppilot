package com.preppilot.identity.application;

public interface ResetMailer {
    void send(String email, String token);
}
