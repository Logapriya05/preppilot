# How PrepPilot is tested

| Kind | Where | What it proves |
| --- | --- | --- |
| Rules | `SchedulerTest`, `ScheduleValidatorTest`, `MasteryModelTest`, `SpacingTest` and others without Spring | Every hard constraint, plans from 6 to 50 days, impossible plans, 400 random plans checked by the separate validator, same input gives same plan |
| Server | `*IntegrationTest`, with the whole app on a real PostgreSQL 17 in Docker | Database rules, ownership between accounts, simultaneous and repeated requests, midnight and clock changes, AI faults against a stand-in server |
| Contract | `ApiContractTest` | The API still matches `docs/api/openapi.json`. After a wanted change run `./mvnw test -Dtest=ApiContractTest -DargLine=-Dopenapi.write=true` and review the difference |
| Pages | `frontend/src/App.test.tsx` | What the pages show and send, with a stand-in server |
| Browser | `e2e/` | Setting up, planning, recording, missing days and updating on the running app, an unreachable AI for hints and for a typed goal, the admin pages, each page scanned for accessibility on a computer and a phone |
| Code checks | Checkstyle, SpotBugs, ESLint, TypeScript | Layout, likely bugs, types |
| Backup | `deploy/free/backup.sh`, run in CI | A copy of a real database is made, restored in an empty one, counted and encrypted |
| Packages | `npm audit`, OSV scanner | Known vulnerabilities |

All of them run in CI on every push, in the order server and pages first, then the browser. Speed is measured by hand, see [performance](performance.md).

## Rules for a new test

- A rule of the domain gets a test without Spring. Anything that depends on the database gets one with PostgreSQL, never an imitation of it.
- Fix the clock and the input. No test may depend on today's date or on another test.
- A fixed bug gets a test that failed before.
- Never switch a test off to make the build pass.

## Not tested

Real AI answers (no key), a real screen reader, older browsers, many people at once, and the hosting services themselves.
