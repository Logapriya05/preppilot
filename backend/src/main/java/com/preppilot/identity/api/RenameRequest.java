package com.preppilot.identity.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RenameRequest(
        @NotBlank(message = "Enter your name.") @Size(max = 80, message = "Use at most 80 characters.")
        String displayName) {}
