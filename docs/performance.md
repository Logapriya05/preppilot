# Performance measurements

Measured on 22 December 2026 on one shared cloud machine with 4 virtual Intel Xeon cores at 2.3 GHz and 15 GB of memory, Java 21 and PostgreSQL 17 in Docker. The load script ran on the same machine as the app. These numbers show that nothing is badly slow. They do not show what a server can handle in production.

## Scheduler

500 runs after 300 to warm up. `./mvnw test -Dtest=SchedulerBenchmark -Dbenchmark=true`

| Days | Topics | Questions | Tasks | p50 ms | p95 ms | Memory per run, MB | Broken constraints |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 30 | 13 | 65 | 187 | 1.02 | 1.78 | 1.5 | 0 |
| 50 | 13 | 65 | 205 | 1.24 | 2.44 | 2.1 | 0 |
| 90 | 13 | 65 | 214 | 2.22 | 3.46 | 3.0 | 0 |
| 180 | 13 | 65 | 220 | 2.42 | 3.64 | 4.7 | 0 |
| 180 | 40 | 1000 | 1105 | 79.03 | 131.50 | 167.6 | 0 |

The last row is far beyond what a plan gets. The bank grew to 806 questions on 28 December 2026, but a plan holds at most 260 of them, see [scheduler](architecture/scheduler.md). That size was not measured on its own.

Version 2 of the scheduler, which evens out the days, was measured the same day. The first version took 0.9 to 2 ms for the first four rows.

## API

10 clients without pauses for 15 seconds after 8 to warm up, each with a 50-day plan. `node perf/api.mjs http://localhost:3000 15 10`

| Request | Count | p50 ms | p95 ms |
| --- | --- | --- | --- |
| /plans/{id}/tasks | 719 | 47.4 | 79.3 |
| /plans/{id}/replan/suggestion | 714 | 38.9 | 69.6 |
| /plans/active | 713 | 15.9 | 29.7 |
| /revision/due | 713 | 15.3 | 28.2 |
| /analytics/overview | 713 | 24.4 | 42.7 |
| /analytics/topics | 712 | 22.7 | 40.2 |
| /questions?size=20 | 710 | 22.7 | 39.6 |
| /questions/budget-pair | 709 | 13.7 | 25.5 |
| All | 5703 | 22.1 | 58.6 |

380 requests a second, no errors.

## Database

No statement took 20 ms or longer during the API run. `QueryCountIntegrationTest` checks that seven main reads use the same number of queries for little and for much data, at most 25. The suggestion for a plan update uses the most, 24, because it gathers everything the scheduler needs.

## Page

The script is 363 kB, about 112 kB compressed. Compression and long caching of the script, styles and fonts were switched on during this review.

## Not measured

AI answer times against the real service, page load on a slow phone or network, and writes under load. The app records scheduler, API, database, plan update and AI times as metrics (`preppilot.replan` covers a whole update), so real use can fill these in.
