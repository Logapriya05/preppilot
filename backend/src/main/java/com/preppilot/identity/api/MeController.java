package com.preppilot.identity.api;

import com.preppilot.identity.application.AccountPrincipal;
import com.preppilot.identity.application.AccountService;
import com.preppilot.shared.security.Limit;
import com.preppilot.shared.security.RateLimiter;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me")
public class MeController {
    private final AccountService accounts;
    private final RateLimiter limiter;

    public MeController(AccountService accounts, RateLimiter limiter) {
        this.accounts = accounts;
        this.limiter = limiter;
    }

    @GetMapping
    AccountResponse me(@AuthenticationPrincipal AccountPrincipal principal) {
        return AccountResponse.from(accounts.requireById(principal.getId()));
    }

    @PutMapping
    AccountResponse rename(@AuthenticationPrincipal AccountPrincipal principal, @Valid @RequestBody RenameRequest body) {
        return AccountResponse.from(accounts.rename(principal.getId(), body.displayName()));
    }

    /** A POST, because the password travels in the body and some proxies drop the body of a DELETE. */
    @PostMapping("/deletion")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal AccountPrincipal principal, @Valid @RequestBody DeleteAccountRequest body) {
        limiter.check(Limit.DELETE_BY_ACCOUNT, principal.getId().toString());
        accounts.delete(principal.getId(), body.password());
    }
}
