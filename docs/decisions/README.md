# Decisions

Each entry gives the choice, the reason and the cost. Decisions for later phases are added when their phase starts.

## 1. One modular application, not microservices

Accounts, plans and attempts change together in one transaction, and there is no scaling need that would justify splitting them. The cost is that module boundaries depend on discipline in review.

## 2. Cookie sessions stored in PostgreSQL, not JWT

The only client is our own page on the same origin. A server-side session can be ended at once, survives a restart, and keeps the credential in an `HttpOnly` cookie that page scripts cannot read. A JWT would stay valid until it expires unless we also kept a revocation list.

Cookies need CSRF protection, so writes must echo the `XSRF-TOKEN` cookie in a header. Each request also reads the session table. Because sessions replace tokens, there is no `/auth/refresh` endpoint, although the specification lists one as representative.

A session ends after 14 days without use. A role change or a disabled account takes effect at the next sign-in; ending existing sessions is phase 2 work.

## 3. UUID identifiers

IDs appear in URLs, and random UUIDs do not reveal how many users or plans exist. They take more space than numbers. Ownership is still checked on every request, because an unguessable ID is not a permission.

## 4. BCrypt at strength 12, passwords of 10 to 72 bytes

BCrypt ignores everything after 72 bytes, so longer passwords are refused instead of silently cut.

## 5. Registration says when an email is taken

The specification requires that password reset never reveals whether an email exists, and sign-in gives one answer for every failure. Registration does reveal it, because hiding it needs email confirmation, which needs a mail provider. Rate limiting in phase 2 reduces the exposure.

## 6. Times are UTC instants from one clock

Code asks an injected `Clock`, so tests can fix the time. Calendar dates will be computed in the user's own time zone.

## 7. Spring Boot 4 instead of 3

The specification asks for Spring Boot 3 and for a supported release, but free support for 3.5, the last 3.x line, ended in June 2026. The owner chose Spring Boot 4 on 22 December 2026, so this replaces the "Spring Boot 3.x" requirement in section 3. Java stays at 21. The version is pinned in `backend/pom.xml`.

Two effects matter for later work. JSON uses Jackson 3 (`tools.jackson`), and Spring AI must be a release line that supports Spring Boot 4. Integration tests start a real server port, because in the mock environment Spring Boot 4 ignores our session cookie settings.

## 8. No Redis

Nothing yet is read often enough to need a cache.
