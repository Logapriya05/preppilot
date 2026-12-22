package com.preppilot.identity.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DeleteAccountRequest(
        @NotBlank(message = "Enter your password.") @Size(max = 200, message = "Use at most 200 characters.")
        String password) {

    /** Keeps the password out of logs and error messages. */
    @Override
    public String toString() {
        return "DeleteAccountRequest[redacted]";
    }
}
