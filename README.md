# PrepPilot

A study planner for coding interviews. PrepPilot builds a day-by-day DSA plan that fits the hours a candidate really has, and replans it when they miss work or get stuck.

**Try it: https://preppilot-sx3e.onrender.com** (free hosting, so the first visit takes a minute or more to wake up)

**Status:** finished in December 2026. No new features are planned.

![The home page with today's tasks](docs/images/dashboard.png)

| Does the work fit? | What would an update change? |
| --- | --- |
| ![Time you have against time you need](docs/images/fit.png) | ![Preview of an updated plan](docs/images/update.png) |

The pictures show the running app with a test account.

## What it does

- Reads your goal from a sentence, such as "interview in 6 weeks, 2 hours a day, weak in graphs", when AI help is on. You check what it understood, then the scheduler builds the roadmap. A form does the same without AI.
- Compares the time you have with the time the work needs, and says so when it does not fit.
- Plans learning, practice, revision and timed tests in an order that respects prerequisites, daily limits and tasks you pinned to a day.
- Suggests an updated plan when you miss tasks, change your hours, or your results differ from what the plan assumed. You see what would move before you accept.
- Offers 806 questions over 13 topics: 65 of our own, with hints, and links to 741 free LeetCode problems. Each one is easy, medium or hard, and has a priority.
- Tracks results, mistakes and an estimated score for each topic.
- Gives admins pages for questions, topics, imports and a change history.

### Must solve, should solve, extra practice

| Priority | Questions | Rule | Used in |
| --- | --- | --- | --- |
| Must solve | 65 | Our own questions, five for each topic, each on a standard pattern. 64 link to a similar LeetCode problem | Every plan, as far as it fits, and timed tests |
| Should solve | 195 | The 15 LeetCode problems that most people solved in each topic, leaving out the 64 above | Plans that have free time, medium ones first |
| Extra practice | 546 | The next most solved problems in each topic, up to 60 in all | Your own choice on the Questions page |

"Most solved" is the number of accepted solutions on LeetCode in a public list. It shows what is popular, not what a certain company asks.

## How it works

```mermaid
flowchart LR
    Browser["React + TypeScript"] -->|"session cookie, CSRF token"| API["Spring Boot 4 API, Java 21"]
    API --> Scheduler["Scheduler: plain Java, no clock, no AI"]
    Scheduler --> Validator["Separate validator"]
    API --> DB[("PostgreSQL")]
    API -.->|"optional, through Spring AI"| AI["AI service: reads a typed goal, words hints"]
```

- **The scheduler is deterministic.** The same input always gives the same plan, so a plan can be explained and tested. A [separate validator](docs/architecture/scheduler.md) that shares no placement code with it checks every plan before it is saved.
- **Updates are safe when things happen at once.** Accepting an update locks the plan and rebuilds its input. If anything changed since the preview, the preview is [refused as outdated](docs/architecture/replanning.md). A request that is sent twice counts once.
- **AI never decides the plan.** [Spring AI](docs/architecture/ai.md) turns a typed goal into a date, hours and weak topics. The server checks them, works out the dates itself, and saves nothing until the candidate confirms. The scheduler does the planning. Apart from that, AI only words hints and explanations, and everything works without it.
- **It is one application, not microservices.** Its size does not need more. The reasons are in the [decisions](docs/decisions/README.md).

A 50-day plan with 65 questions takes about 1.2 ms at the median on a 4-core test machine ([measurements](docs/performance.md)). 221 server tests, most of them on a real PostgreSQL, 30 page tests and 3 browser journeys run [on every push](docs/testing.md).

## Known limitations

- The target role, company and language are saved but do not change the plan, because there is no evidence behind such weights.
- AI help, the typed goal included, needs a free key that the live site may not have, and it has never run against a real AI service, only against stand-ins. How well a real model reads a goal is not measured.
- Password reset by email is switched off on the live site, and a signed-in user cannot change a password.
- The live database is not backed up beyond the 6 hours that the free plan keeps. Do not store anything there that you cannot lose.
- PrepPilot runs no code. Results are what the candidate reports.
- The scheduler's weights, topic scores and revision intervals are judgement calls, not backed by a study.

[All known limits](docs/limitations.md)

## How it was built

The code was written with Claude, an AI coding tool, from a written specification. Logapriya directed the work and made the product decisions. The commit history shows the AI's authorship.

## Run it

You need Docker.

```
docker compose up --build
```

Open http://localhost:3000. To try the AI help, set `PREPPILOT_AI_KEY` first. Emails sent by the app appear at http://localhost:8025. The database keeps its data between runs; `docker compose down -v` erases it.

### Admin pages

Admins can add, change, archive and import questions, and manage topics, at `/admin`. To make an account an admin, register it, run this with your email, then sign in again:

```
docker compose exec postgres psql -U preppilot -c "update users set role = 'ADMIN' where email = 'you@example.com'"
```

## Develop

You need Java 21, Node 22 and Docker.

```
docker compose up -d postgres mail
cd backend && SPRING_PROFILES_ACTIVE=local ./mvnw spring-boot:run
cd frontend && npm ci && npm run dev
```

The page is at http://localhost:5173 and the API browser is at http://localhost:8080/swagger-ui.html.

## Test

```
cd backend && ./mvnw verify                          # starts its own PostgreSQL in Docker, also checks the code
cd frontend && npm run lint && npm test && npm run build
cd e2e && npm ci && npx playwright install chromium && npm test    # needs the running app from "Run it"
```

## Configuration

| Variable | Needed | Meaning |
| --- | --- | --- |
| `PREPPILOT_DB_URL`, `PREPPILOT_DB_USER` | Deployed | Database address and user |
| `PREPPILOT_DB_PASSWORD` | Deployed | No default outside the `local` profile, so a missing one stops startup |
| `PREPPILOT_PUBLIC_URL` | Deployed | Address people open, used in emails |
| `PREPPILOT_MAIL_HOST`, `_PORT`, `_USER`, `_PASSWORD`, `_FROM` | Deployed | SMTP server for password reset |
| `PREPPILOT_AI_KEY` | No | Key of the AI service. Without it the AI help is hidden and everything else works |
| `PREPPILOT_AI_SERVICE`, `PREPPILOT_AI_URL` | No | `claude` (default), or `chat-completions` with the address of a service such as Groq. Free hosting is already set to Groq |
| `PREPPILOT_AI_MODEL`, `_INPUT_PRICE`, `_OUTPUT_PRICE` | No | Model, and its price in US dollars per million tokens. Change them together |
| `PREPPILOT_AI_DAILY_BUDGET_USD` | No | AI help stops for the day at this estimated cost, 2 by default |
| `PREPPILOT_SECURE_COOKIES` | No | `true` by default; cookies then need HTTPS |
| `SPRING_PROFILES_ACTIVE` | Yes | `local`, or `prod` for JSON logs and no API browser |

## Documents

- [Architecture](docs/architecture/overview.md)
- [Scheduler](docs/architecture/scheduler.md)
- [AI help](docs/architecture/ai.md)
- [Database](docs/architecture/database.md)
- [Putting it online for free](docs/free-hosting.md)
- [Demo script](docs/demo.md)
- [Security and privacy](docs/security.md)
- [Performance](docs/performance.md)
- [How it is tested](docs/testing.md)
- [API](docs/api/README.md)
- [Known limits](docs/limitations.md)
- [Decisions](docs/decisions/README.md)
- [Requirement checklist](docs/requirements.md)
- [Every point of the acceptance checklist](docs/traceability.md) and the [completion report](docs/completion-report.md)
- [Brand colors](docs/brand.md)
