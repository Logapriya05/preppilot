package com.preppilot.identity.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
        @NotBlank(message = "Open the link from your email again.") @Size(max = 100, message = "This link is not valid.")
        String token,
        @NotNull(message = "Enter a password.")
        @Size(min = 10, max = 72, message = "Use between 10 and 72 characters.")
        String password) {

    /** Keeps the token and password out of logs and error messages. */
    @Override
    public String toString() {
        return "ResetPasswordRequest[redacted]";
    }
}
