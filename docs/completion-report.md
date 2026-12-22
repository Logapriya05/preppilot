# Completion report

22 December 2026. It covers version 0.1 of PrepPilot against the 847 points of the owner's acceptance checklist. The proof for each point is in [traceability](traceability.md).

**The app is built and tested, but it is not online yet, so the checklist is not complete.**

| Status | Points |
| --- | --- |
| Done | 827 |
| Partly done | 6 |
| Missing | 0 |
| Waiting for something outside the code | 8 |
| Does not apply, by the owner's decision | 6 |

## Open points

| Points | What is open | What would close it |
| --- | --- | --- |
| 630, 745 to 749, 752 | Nothing runs on a public server, so HTTPS, backups, secrets and logs there are prepared but not proven | The owner signs up at Neon and Render, both free, see [free hosting](free-hosting.md) |
| 669 | Speed, tokens and cost of real AI answers are not measured | An AI key, which costs money. The owner declined |
| 741 | `main` is not protected | A paid GitHub plan or a public repository |
| 9, 10 | No written report before and after each phase was made at the time | Nothing. Writing them now would be made up |
| 840, 842, 844 | They ask that nothing else is open | The points above |

Points 33, 84, 723, 743, 744 and 781 do not apply: the owner chose Spring Boot 4, sessions instead of tokens were selected, Redis is not used, and AWS costs money.

## Checks and results

| Command | Result |
| --- | --- |
| `cd backend && ./mvnw verify` | 200 tests passed, no Checkstyle or SpotBugs findings |
| `cd frontend && npm run lint && npm test && npm run build` | No findings, 26 tests passed, build finished |
| `cd e2e && npm test` | 3 browser journeys passed, with accessibility scans and an unreachable AI |
| `npm audit` and the OSV scanner in CI | No known flaw in the npm packages or the 155 Java packages |
| `./mvnw test -Dtest=SchedulerBenchmark -Dbenchmark=true` | A 50-day plan in 1.2 ms at the median, no broken constraint, see [performance](performance.md) |

The same checks run on GitHub with every push, starting from an empty machine.

## Found and fixed in this round

- Previewing a plan update failed when the new plan had more timed tests than the old one.
- An AI answer without a stated end would have caused an internal error.

## Known limits

See [known limits](limitations.md) and the open points in [security](security.md). The main ones: results are what candidates report, all weights are judgement calls, and the AI help has only been tested against a stand-in.
