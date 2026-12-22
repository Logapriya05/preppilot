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
- [x] Finished, comfortable and weak topics (4.2), as a rating the candidate sets
- [x] Snapshot of all inputs kept with each plan version (4.2)

## Phase 3: catalogue

- [x] Topics with prerequisites, cycles refused (5)
- [x] 65 original questions over 13 topics, with source, licence and progressive hints (5)
- [x] Library with topic, difficulty and title filters and paging (5)
- [x] Admin API to create, change, archive and import (5)
- [ ] Admin screens: API only for now. Admins are set in the database.

## Phase 4: scheduler

- [x] Deterministic engine without Spring, database or AI (6)
- [x] Separate validator for the hard constraints, run on every plan (6)
- [x] Feasibility with reasons, and trade-offs the candidate must accept (6)
- [x] Test matrix and 400 random plans checked by the validator (6)
- [ ] Repair pass (6): not built, see decision 14

## Phase 5: plans and screens

- [x] Versioned plans, one active per account, enforced by the database (7)
- [x] Setup, feasibility review, dashboard and roadmap (15.1)
- [x] Mark done, skip, pin, and the reason for each task (7.4)
- [ ] Diagnostic (4.3): the self-rating of topics stands in for it

## Phase 6: performance

- [x] Attempts with outcome, time, hints, confidence, mistake, note and language, never changed after saving (8.1)
- [x] Mastery estimate with its parts, sample size and a provisional label, and a saved trend (8.2)
- [x] Overview, topics and weekly trend (8.3)
- [ ] Assessment scores (8.3): need assessments
- [ ] Mastery trend per topic on the page: the API has it, the page shows only the current value

## Phase 7: revision

- [x] Queue with recall ratings, bounded intervals and a policy version (9)
- [x] One open review per question, enforced by the database, with history kept (9)
- [x] Moving a review with a recorded reason (9)
- [x] Overdue revisions in the plan when it is updated (9)

## Phase 8: adaptation

- [x] Suggested updates for missed tasks, changed hours or date, and weak or strong results (7.1)
- [x] Preview with changes, reasons and feasibility that never touches the plan (7.2)
- [x] Accepting makes a new version in one transaction, rejecting changes nothing (7.2)
- [x] Finished and skipped tasks, old versions and feasible pins are preserved (7.3)
- [x] Repeated requests, stale previews and simultaneous updates are handled and tested on PostgreSQL (7.3)
- [x] Trigger, algorithm version, input, changes and reasons are kept for each update (7.4)
- [ ] A page to browse the tasks of an old version: the API has it, the page lists only the changes

## Phase 9: AI

- [x] Hint, full solution on request, explanation at three levels, complexity review (11.1, 14)
- [x] Provider interface, timeout, one retry for passing faults, a limit on calls at once (11.3)
- [x] Answers checked against a strict schema, malformed ones rejected (11.3)
- [x] Limits on tokens, calls per account and cost per day, with usage records that hold no text (11.3)
- [x] User text kept apart from the instructions, no tools, no way to change plans or estimates (11.2, 11.3)
- [x] Outage, timeout, refusal, wrong key and missing key tested; attempts and setup keep working (11.3)
- [x] AI answers labelled as such, and AI hints counted in the result (11.3)
- [ ] A run against the real service: tested only against a stand-in server, because no key is available yet
- [ ] Sorting mistakes from notes and summarising progress (11.1): allowed by the specification, not built. The candidate picks the mistake, and the progress page and reasons already use plain words.

## Later phases

- [ ] 10. Hardening: performance measurements, accessibility review, security notes (16, 17)
- [ ] 11. Deployment to AWS, demo (19)
- [ ] Assessments beyond the diagnostic (10): not assigned to a phase in the specification; planned after phase 7
