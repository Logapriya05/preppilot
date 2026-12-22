package com.preppilot.identity.application;

import com.preppilot.identity.domain.User;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.stereotype.Component;

/** Signs an account out everywhere. */
@Component
public class AccountSessions {
    private final FindByIndexNameSessionRepository<? extends Session> sessions;

    public AccountSessions(FindByIndexNameSessionRepository<? extends Session> sessions) {
        this.sessions = sessions;
    }

    public void endAll(User user) {
        sessions.findByPrincipalName(user.getEmail()).keySet().forEach(sessions::deleteById);
    }
}
