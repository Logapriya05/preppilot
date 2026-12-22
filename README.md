# PrepPilot

PrepPilot builds a DSA study plan that fits the time a candidate really has, and replans it when they miss work or get stuck. The schedule comes from a deterministic engine. AI only explains and gives hints.

**Current state: phase 1 (foundation).** You can register, sign in and sign out. Study plans are not built yet. See [the requirement checklist](docs/requirements.md).

## Run it

You need Docker.

```
docker compose up --build
```

Open http://localhost:3000. The database keeps its data between runs; `docker compose down -v` erases it.

## Develop

You need Java 21, Node 22 and Docker.

```
docker compose up -d postgres
cd backend && SPRING_PROFILES_ACTIVE=local ./mvnw spring-boot:run
cd frontend && npm ci && npm run dev
```

The page is at http://localhost:5173 and the API browser is at http://localhost:8080/swagger-ui.html.

## Test

```
cd backend && ./mvnw verify                          # starts its own PostgreSQL in Docker
cd frontend && npm run lint && npm test && npm run build
```

## Configuration

| Variable | Needed | Meaning |
| --- | --- | --- |
| `PREPPILOT_DB_URL`, `PREPPILOT_DB_USER` | Deployed | Database address and user |
| `PREPPILOT_DB_PASSWORD` | Deployed | No default outside the `local` profile, so a missing one stops startup |
| `PREPPILOT_SECURE_COOKIES` | No | `true` by default; cookies then need HTTPS |
| `SPRING_PROFILES_ACTIVE` | Yes | `local`, or `prod` for JSON logs and no API browser |

## Documents

- [Architecture](docs/architecture/overview.md)
- [Decisions](docs/decisions/README.md)
- [Requirement checklist](docs/requirements.md)
- [Brand colors](docs/brand.md)
