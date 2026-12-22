package com.preppilot.identity.api;

import com.preppilot.identity.application.AccountPrincipal;
import com.preppilot.identity.application.AccountService;
import com.preppilot.identity.application.PasswordResetService;
import com.preppilot.identity.domain.User;
import com.preppilot.shared.error.ApiException;
import com.preppilot.shared.security.Limit;
import com.preppilot.shared.security.RateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AccountService accounts;
    private final PasswordResetService resets;
    private final RateLimiter limiter;
    private final AuthenticationManager authentication;
    private final SecurityContextRepository contexts;
    private final CsrfTokenRepository csrfTokens;

    public AuthController(AccountService accounts, PasswordResetService resets, RateLimiter limiter,
            AuthenticationManager authentication,
            SecurityContextRepository contexts, CsrfTokenRepository csrfTokens) {
        this.accounts = accounts;
        this.resets = resets;
        this.limiter = limiter;
        this.authentication = authentication;
        this.contexts = contexts;
        this.csrfTokens = csrfTokens;
    }

    /** Reading the token makes Spring Security set the XSRF-TOKEN cookie that the client must echo. */
    @GetMapping("/csrf")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void csrf(CsrfToken token) {
        token.getToken();
    }

    /** Creates the account and signs it in. */
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    AccountResponse register(@Valid @RequestBody RegisterRequest body, HttpServletRequest request,
            HttpServletResponse response) {
        limiter.check(Limit.REGISTER_BY_ADDRESS, request.getRemoteAddr());
        User user = accounts.register(body.email(), body.displayName(), body.password());
        signIn(body.email(), body.password(), request, response);
        return AccountResponse.from(user);
    }

    @PostMapping("/login")
    AccountResponse login(@Valid @RequestBody LoginRequest body, HttpServletRequest request,
            HttpServletResponse response) {
        String address = request.getRemoteAddr();
        limiter.check(Limit.LOGIN_BY_ADDRESS, address);
        limiter.check(Limit.LOGIN_BY_ACCOUNT, address + " " + User.normalizeEmail(body.email()));
        AccountPrincipal principal = signIn(body.email(), body.password(), request, response);
        return AccountResponse.from(accounts.requireById(principal.getId()));
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout(HttpServletRequest request, HttpServletResponse response) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
        csrfTokens.saveToken(null, request, response);
    }

    /** Always answers the same way, whether or not the email has an account. */
    @PostMapping("/password/forgot")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void forgotPassword(@Valid @RequestBody ForgotPasswordRequest body, HttpServletRequest request) {
        if (!resets.isOn()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "MAIL_OFF",
                    "Password reset by email isn’t set up on this site yet.");
        }
        limiter.check(Limit.RESET_BY_ADDRESS, request.getRemoteAddr());
        limiter.check(Limit.RESET_BY_EMAIL, User.normalizeEmail(body.email()));
        resets.request(body.email());
    }

    @PostMapping("/password/reset")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void resetPassword(@Valid @RequestBody ResetPasswordRequest body, HttpServletRequest request) {
        limiter.check(Limit.RESET_BY_ADDRESS, request.getRemoteAddr());
        resets.reset(body.token(), body.password());
    }

    private AccountPrincipal signIn(String email, String password, HttpServletRequest request,
            HttpServletResponse response) {
        Authentication result;
        try {
            result = authentication.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(User.normalizeEmail(email), password));
        } catch (BadCredentialsException | DisabledException e) {
            // One answer for every case, so the response does not reveal which emails exist.
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "That email and password do not match.");
        }
        // A new session ID on sign-in prevents session fixation.
        if (request.getSession(false) != null) {
            request.changeSessionId();
        }
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(result);
        SecurityContextHolder.setContext(context);
        contexts.saveContext(context, request, response);
        return (AccountPrincipal) result.getPrincipal();
    }
}
