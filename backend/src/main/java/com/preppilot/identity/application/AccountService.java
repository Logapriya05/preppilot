package com.preppilot.identity.application;

import com.preppilot.identity.domain.User;
import com.preppilot.identity.infrastructure.UserRepository;
import com.preppilot.shared.audit.AuditAction;
import com.preppilot.shared.audit.AuditLog;
import com.preppilot.shared.error.ApiException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {
    /** BCrypt reads at most 72 bytes; longer passwords are refused rather than silently cut. */
    private static final int MAX_PASSWORD_BYTES = 72;

    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final AccountSessions sessions;
    private final AuditLog audit;
    private final Clock clock;

    public AccountService(UserRepository users, PasswordEncoder passwords, AccountSessions sessions, AuditLog audit,
            Clock clock) {
        this.users = users;
        this.passwords = passwords;
        this.sessions = sessions;
        this.audit = audit;
        this.clock = clock;
    }

    public User register(String email, String displayName, String password) {
        requireUsablePassword(password);
        if (users.existsByEmail(User.normalizeEmail(email))) {
            throw emailTaken();
        }
        try {
            User user = users.saveAndFlush(
                    User.register(email, displayName, passwords.encode(password), clock.instant()));
            audit.record(user.getId(), AuditAction.ACCOUNT_CREATED, user.getId());
            return user;
        } catch (DataIntegrityViolationException e) {
            // Two simultaneous registrations can both pass the check above; the unique constraint decides.
            if (users.existsByEmail(User.normalizeEmail(email))) {
                throw emailTaken();
            }
            throw e;
        }
    }

    static void requireUsablePassword(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PASSWORD_TOO_LONG", "Use a shorter password.");
        }
    }

    @Transactional
    public User rename(UUID id, String displayName) {
        User user = requireById(id);
        user.rename(displayName, clock.instant());
        return user;
    }

    /** Erases the account. The database removes the rows that belong to it; see decision 11. */
    @Transactional
    public void delete(UUID id, String password) {
        User user = requireById(id);
        if (!passwords.matches(password, user.getPasswordHash())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "WRONG_PASSWORD", "That password is not correct.");
        }
        users.delete(user);
        users.flush();
        audit.record(null, AuditAction.ACCOUNT_DELETED, id);
        sessions.endAll(user);
    }

    public User requireById(UUID id) {
        return users.findById(id)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Sign in to continue."));
    }

    private static ApiException emailTaken() {
        return new ApiException(HttpStatus.CONFLICT, "EMAIL_TAKEN", "An account with this email already exists.");
    }
}
