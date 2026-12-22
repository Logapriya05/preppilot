# Architecture

One Spring Boot application, one PostgreSQL database and one React client. The client is served by nginx, which passes `/api` to the backend, so the browser sees a single origin.

## Modules

Each feature is a package under `com.preppilot` with `api`, `application`, `domain` and `infrastructure` inside. A module calls another only through its `application` package.

| Module | Responsibility | State |
| --- | --- | --- |
| `shared` | Errors, security setup, clock, request IDs | Built |
| `identity` | Accounts and sessions | Built |
| `candidate` | Profile, preferences, availability | Built |
| `catalog` | Topics, prerequisites, questions, content management | Built |
| `scheduler` | Plain Java planning engine, no Spring or database | Built, see [scheduler](scheduler.md) |
| `planning` | Plans, versions, tasks | Built |
| `performance` | Attempts, analytics and [mastery estimates](mastery.md) | Built |
| `revision` | Revision queue | Built |
| `assessment` | Diagnostic and timed tests | After phase 7 |
| `adaptation` | Replan preview, diff and acceptance | Phase 8 |
| `ai` | Hints and explanations behind a provider interface | Phase 9 |

## Planned domain model

- A **user** has one profile, preferences, availability rules and dated exceptions.
- A **plan** belongs to a user and has many **plan versions**. One is active.
- A plan version stores the snapshot of inputs it was built from, and has many **scheduled tasks**. Each material task has a **decision** with reason codes and score parts.
- An **attempt** belongs to a user and a question, and may point to a task. Attempts are only ever added.
- A **revision item** comes from an attempt. A **mastery snapshot** is computed from attempts and names its model version.
- A **rescheduling event** links a trigger and its idempotency key to the version it started from and the one it produced.

## A request

1. The request gets a correlation ID, which appears in its logs, its response header and any error body.
2. Spring Security loads the session from PostgreSQL and checks the CSRF token on writes.
3. The controller validates the body and calls an application service.
4. Any failure becomes the one error shape in `ApiError`. Internal details stay in the log.

## Risks

- The scheduler's weights are judgement calls until real use tests them. They will be versioned and labelled as such.
- Replanning at the same moment from two tabs can conflict. Phase 8 needs concurrency tests against real PostgreSQL.
- The question bank must be original or licensed, so it will start small.
