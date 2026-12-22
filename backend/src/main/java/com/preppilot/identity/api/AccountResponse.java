package com.preppilot.identity.api;

import com.preppilot.identity.domain.Role;
import com.preppilot.identity.domain.User;
import java.time.Instant;
import java.util.UUID;

public record AccountResponse(UUID id, String email, String displayName, Role role, Instant createdAt) {
    static AccountResponse from(User user) {
        return new AccountResponse(
                user.getId(), user.getEmail(), user.getDisplayName(), user.getRole(), user.getCreatedAt());
    }
}
