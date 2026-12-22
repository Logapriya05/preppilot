# Requirement checklist

Done means built and covered by a passing test. Section numbers refer to the specification.

## Phase 1: foundation

- [x] Spring Boot 4 (changed from 3, see decision 7), Maven Wrapper, Java 21 (3)
- [x] PostgreSQL with Flyway, tested from an empty database (13.1)
- [x] Standard error body with correlation ID (14.1)
- [x] Health and readiness checks, with metrics for admins only (17.1, 17.2)
- [x] Register, sign in, sign out, current account (4.1)
- [x] BCrypt hashing, CSRF protection, new session ID on sign-in (4.1, 14.2)
- [x] Duplicate emails rejected, also when requests race (4.1)

Started early, because the owner asked for the look first:

- [x] Landing, register, sign-in and signed-in home pages (15.1)
- [x] Route guards, typed API client, central error handling (15.2)
- [x] Docker Compose for all three parts, checked with a browser run (19.1)
- [ ] CI workflow (19.2): written, never run, because there is no repository yet

## Phase 2: identity and profile

- [x] Password reset with expiring, single-use links (4.1)
- [x] Rate limits on sign-in, registration, reset and deletion (4.1, 14.2)
- [x] Name change and account deletion (4.1)
- [x] Goal, preferences, weekly hours and dated exceptions, with bounds (4.2)
- [x] Warning when the daily target does not fit (4.2)
- [x] Ownership tests between two accounts (16)
- [ ] Completed topics, strengths and weaknesses (4.2): need the topic catalogue, phase 3
- [ ] Profile snapshot kept with each plan (4.2): phase 5

## Later phases

- [ ] 3. Topics, prerequisites, questions, admin tools, seed content (5)
- [ ] 4. Scheduling engine with its validator, feasibility and test matrix (6)
- [ ] 5. Plan versions, onboarding screens, dashboard, roadmap, diagnostic (4.3, 7.4, 15.1)
- [ ] 6. Attempts, mastery estimates, analytics (8)
- [ ] 7. Revision queue (9)
- [ ] 8. Replan preview, diff, acceptance, concurrency (7)
- [ ] 9. AI hints and explanations (11)
- [ ] 10. Hardening: performance measurements, accessibility review, security notes (16, 17)
- [ ] 11. Deployment to AWS, demo (19)
- [ ] Assessments beyond the diagnostic (10): not assigned to a phase in the specification; planned after phase 7
