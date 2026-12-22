package com.preppilot.identity.api;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "Enter your name.") @Size(max = 80, message = "Use at most 80 characters.")
        String displayName,
        @NotBlank(message = "Enter your email.") @Email(message = "Enter a valid email address.")
        @Size(max = 254, message = "Use at most 254 characters.")
        String email,
        @NotNull(message = "Enter a password.")
        @Size(min = 10, max = 72, message = "Use between 10 and 72 characters.")
        String password) {

    /** Keeps the password out of logs and error messages. */
    @Override
    public String toString() {
        return "RegisterRequest[redacted]";
    }
}
