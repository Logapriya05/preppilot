package com.preppilot.shared.audit;

import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Records a change in the same transaction as the change itself, so neither exists without the other. */
@Component
public class AuditLog {
    private final AuditEventRepository events;
    private final Clock clock;

    AuditLog(AuditEventRepository events, Clock clock) {
        this.events = events;
        this.clock = clock;
    }

    /** actorId is null once the account behind it is gone. */
    @Transactional
    public void record(UUID actorId, AuditAction action, Object subject) {
        events.save(new AuditEvent(actorId, action, subject.toString(), clock.instant()));
    }
}
