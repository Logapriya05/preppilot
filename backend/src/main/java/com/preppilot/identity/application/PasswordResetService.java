package com.preppilot.identity.application;

import com.preppilot.identity.domain.PasswordResetToken;
import com.preppilot.identity.domain.User;
import com.preppilot.identity.domain.UserStatus;
import com.preppilot.identity.infrastructure.PasswordResetTokenRepository;
import com.preppilot.identity.infrastructure.UserRepository;
import com.preppilot.shared.audit.AuditAction;
import com.preppilot.shared.audit.AuditLog;
import com.preppilot.shared.error.ApiException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.scheduling.annotation.Async;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class PasswordResetService {
    private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);
    private static final Duration LIFETIME = Duration.ofMinutes(30);

    private final UserRepository users;
    private final PasswordResetTokenRepository tokens;
    private final PasswordEncoder passwords;
    private final AccountSessions sessions;
    private final ResetMailer mailer;
    private final TransactionTemplate transaction;
    private final AuditLog audit;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public PasswordResetService(UserRepository users, PasswordResetTokenRepository tokens, PasswordEncoder passwords,
            AccountSessions sessions, ResetMailer mailer, TransactionTemplate transaction, AuditLog audit,
            Clock clock) {
        this.users = users;
        this.tokens = tokens;
        this.passwords = passwords;
        this.sessions = sessions;
        this.mailer = mailer;
        this.transaction = transaction;
        this.audit = audit;
        this.clock = clock;
    }

    public boolean isOn() {
        return mailer.isOn();
    }

    /** Runs after the response is sent, so response time does not reveal whether the account exists. */
    @Async
    public void request(String email) {
        users.findByEmail(User.normalizeEmail(email))
                .filter(user -> user.getStatus() == UserStatus.ACTIVE)
                .ifPresent(this::issue);
    }

    private void issue(User user) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        transaction.executeWithoutResult(status -> {
            tokens.deleteAllFor(user.getId());
            tokens.save(new PasswordResetToken(hash(token), user.getId(), clock.instant().plus(LIFETIME)));
        });
        try {
            mailer.send(user.getEmail(), token);
        } catch (MailException e) {
            log.error("Could not send a password reset email to user {}", user.getId(), e);
        }
    }

    /** Uses up the token, changes the password and signs the account out everywhere. */
    @Transactional
    public void reset(String token, String newPassword) {
        AccountService.requireUsablePassword(newPassword);
        Instant now = clock.instant();
        String tokenHash = hash(token);
        PasswordResetToken found = tokens.findById(tokenHash)
                .filter(candidate -> !candidate.isExpired(now))
                .orElseThrow(PasswordResetService::invalidLink);
        User user = users.findById(found.getUserId()).orElseThrow(PasswordResetService::invalidLink);
        if (tokens.consume(tokenHash) != 1) {
            throw invalidLink();
        }
        user.changePassword(passwords.encode(newPassword), now);
        sessions.endAll(user);
        audit.record(user.getId(), AuditAction.PASSWORD_RESET, user.getId());
    }

    private static ApiException invalidLink() {
        return new ApiException(HttpStatus.BAD_REQUEST, "RESET_LINK_INVALID",
                "This link has expired or was already used. Ask for a new one.");
    }

    private static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
