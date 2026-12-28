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
- [x] CI workflow (19.2), first run on 22 December 2026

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
- [x] 65 original questions over 13 topics, with source, licence and progressive hints (5), and 741 links to LeetCode problems without their text
- [x] Library with topic, difficulty and title filters and paging (5)
- [x] Admin API to create, change, archive and import (5)
- [x] Admin screens for topics, questions, import and source checks, closed to candidates (5, 15.1). Admins are set in the database.

## Phase 4: scheduler

- [x] Deterministic engine without Spring, database or AI (6)
- [x] Separate validator for the hard constraints, run on every plan (6)
- [x] Feasibility with reasons, and trade-offs the candidate must accept (6)
- [x] Test matrix and 400 random plans checked by the validator (6)
- [x] Repair pass that evens out the days (6), see decision 14

## Phase 5: plans and screens

- [x] Versioned plans, one active per account, enforced by the database (7)
- [x] Setup, feasibility review, dashboard and roadmap (15.1)
- [x] Mark done, skip, pin, and the reason for each task (7.4)

## Phase 6: performance

- [x] Attempts with outcome, time, hints, confidence, mistake, note and language, never changed after saving (8.1)
- [x] Mastery estimate with its parts, sample size and a provisional label, and a saved trend (8.2)
- [x] Overview, topics and weekly trend (8.3)
- [x] Mastery trend per topic on the page, one point for each day with a result (8.3)
- [x] Count of the mistakes a candidate picked, on the progress page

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
- [x] A read-only page with the tasks of each earlier version

## Phase 9: AI

- [x] Hint, full solution on request, explanation at three levels, complexity review (11.1, 14)
- [x] Provider interface, timeout, one retry for passing faults, a limit on calls at once (11.3)
- [x] Answers checked against a strict schema, malformed ones rejected (11.3)
- [x] Limits on tokens, calls per account and cost per day, with usage records that hold no text (11.3)
- [x] User text kept apart from the instructions, no tools, no way to change plans or estimates (11.2, 11.3)
- [x] Outage, timeout, refusal, wrong key and missing key tested; attempts and setup keep working (11.3)
- [x] AI answers labelled as such, and AI hints counted in the result (11.3)
- [ ] A run against the real service: tested only against a stand-in server, because no key is available yet
- [x] Suggesting the mistake from a note, summing up progress and wording the reasons for a task (11.1)

## Timed tests

- [x] Tests of one topic or mixed, with topic and difficulty coverage and new questions first (10)
- [x] Same input, same questions; the rule version is kept with each test (10)
- [x] Time kept by the server, submission, expiry and results that cannot change (10)
- [x] Score by topic and difficulty with time, and answers that feed mastery and planning (8.3, 10)
- [x] Optional first test before a plan (4.3), with an optional confidence question

## Phase 10: hardening

- [x] Scheduler, API, query counts and page size measured (17.3), see [performance](performance.md)
- [x] Metrics for scheduler, API and AI times and AI tokens, for admins only (17.2)
- [x] Security review and notes (16), see [security](security.md)
- [x] Automatic accessibility scan of the main pages, computer and phone (17.3)
- [x] Critical scenario of section 18.3 as a browser test. The AI outage step runs in it too.
- [ ] Accessibility with a real screen reader: not tried
- [x] Scan of Java dependencies in CI
- [x] Change history for admins (16)

## Phase 11: deployment

- [x] Production setup with HTTPS, limits and health checks (19)
- [x] Hosting guide, demo script and database diagram (19.3, 23)
- [x] CI on every push; a push that passes goes online by itself (19.2)
- [x] Online on free hosting with Render and Neon, checked on 23 December 2026, see the [completion report](completion-report.md)
- [x] Daily backup, restored on trial each time. It starts once the owner adds two secrets, see [free hosting](free-hosting.md)
