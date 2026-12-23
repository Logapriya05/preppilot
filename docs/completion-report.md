# Completion report

23 December 2026. It covers version 0.1 of PrepPilot against the 847 points of the owner's acceptance checklist. The proof for each point is in [traceability](traceability.md).

**The app is built, tested and online at https://preppilot-sx3e.onrender.com. Ten points are still open, so the checklist is not complete.**

| Status | Points |
| --- | --- |
| Done | 831 |
| Partly done | 9 |
| Missing | 0 |
| Waiting for something outside the code | 1 |
| Does not apply, by the owner's decision | 6 |

## Open points

| Points | What is open | What would close it |
| --- | --- | --- |
| 745 | The nightly backup is built and tested but not switched on, so the online database can go back only 6 hours | Two secrets that only the owner can add, free, see [free hosting](free-hosting.md) |
| 637 | The database account with limited rights is built and tested, but the version that has it is not live yet | A successful deployment |
| 747 | The online database accepts any address that has the password | A paid Neon plan |
| 669 | Speed, tokens and cost of real AI answers are not measured | A free Groq key from the owner, or a paid Claude key |
| 741 | `main` is not protected | A paid GitHub plan or a public repository |
| 9, 10 | No written report before and after each phase was made at the time | Nothing. Writing them now would be made up |
| 840, 842, 844 | They ask that nothing else is open | The points above |

Points 33, 84, 723, 743, 744 and 781 do not apply: the owner chose Spring Boot 4, sessions instead of tokens were selected, Redis is not used, and the owner decided against AWS and had it removed.

## Checks and results

| Command | Result |
| --- | --- |
| `cd backend && ./mvnw verify` | 206 tests passed, no Checkstyle or SpotBugs findings |
| `cd frontend && npm run lint && npm test && npm run build` | No findings, 26 tests passed, build finished |
| `cd e2e && npm test` | 3 browser journeys passed, with accessibility scans and an unreachable AI |
| `deploy/free/backup.sh` in CI and by hand | The copy was restored and counted; the app ran on it |
| `npm audit` and the OSV scanner in CI | No known flaw in the npm packages or the 155 Java packages |
| `./mvnw test -Dtest=SchedulerBenchmark -Dbenchmark=true` | A 50-day plan in 1.2 ms at the median, no broken constraint, see [performance](performance.md) |

The same checks run on GitHub with every push, starting from an empty machine.

## Checks on the live site

On 23 December 2026, with the version `bb1dcca`. The version after it, `021de92`, passed all tests but did not go live:

- Two test accounts were made in a real browser and deleted again. In between, one of them planned 50 days, saved a result, changed its hours and accepted the updated plan.
- The second account got 404 for the first one's plan and 403 for the admin pages.
- HTTPS, the certificate, cookies, security headers and health checks were read from the site. Settings, logs and the database version were read in Render and Neon.
- Most pages took one to two seconds. Starting a plan took 9 seconds and signing up 5 to 9.
- AI help and password reset by email are switched off there and say so.

## Found and fixed before going online

- Previewing a plan update failed when the new plan had more timed tests than the old one.
- An AI answer without a stated end would have caused an internal error.

## Known limits

See [known limits](limitations.md) and the open points in [security](security.md). The main ones: results are what candidates report, all weights are judgement calls, and the AI help has only been tested against stand-ins.
