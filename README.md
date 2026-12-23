# PrepPilot

PrepPilot builds a DSA study plan that fits the time a candidate really has, and replans it when they miss work or get stuck. The schedule comes from a deterministic engine. AI only explains and gives hints.

**Online at https://preppilot-sx3e.onrender.com**, on free hosting that needs about a minute to wake up. You can set a goal, hours and topics, see whether the work fits, follow a day-by-day plan, record results, take timed tests, revise on time and see your progress. When you miss work or your results or hours change, it suggests an updated plan and shows what would move. With an AI key it also gives hints and explanations. See [the requirement checklist](docs/requirements.md).

![The home page with today's tasks](docs/images/dashboard.png)

| Does the work fit? | What would an update change? |
| --- | --- |
| ![Time you have against time you need](docs/images/fit.png) | ![Preview of an updated plan](docs/images/update.png) |

The pictures show the running app with a test account.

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
