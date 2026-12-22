# Scheduler

The engine in `com.preppilot.scheduler` is plain Java. The same input always gives the same schedule: there is no clock, random number or AI in it, and ties are broken by ID.

## Method

1. Order the topics by prerequisite. A cycle is an error.
2. Work out what is required: learning each unfinished topic and a minimum number of questions in it. All other questions are optional.
3. Walk through the days. On each day, repeatedly pick the best task that is allowed and fits, until the day is full.
4. Check the result with `ScheduleValidator`, which shares no placement code with the engine. A violation is a bug, so the request fails and no plan is saved.

Three attempts are made in order, and the first that covers all required work wins:

| Attempt | Order of work | Spare time |
| --- | --- | --- |
| Even pace | Revisions, tests, then new work, spread to the deadline | 10% of each day |
| Required first | Required work, then everything else | 10% of each day |
| Required first, no spare | The same | None |

If none works, the plan is infeasible and the findings say how many minutes are missing.

## Hard constraints

- No day goes over its study minutes, daily question limit or hard question limit.
- A topic starts only after its prerequisites are learned and practised.
- A question is practised once, and only after every topic it is tagged with has been learned.
- Pinned tasks stay on their day. If that is impossible, the engine says so instead of moving them.

Revisions do not count toward the daily question limit. This is why a long day can have free time while an optional question is left out.

## Priority

Among allowed tasks, the highest weighted sum wins:

| Part | Weight | Meaning |
| --- | --- | --- |
| Weakness | 0.25 | How weak the topic is |
| Focus | 0.20 | Stay with the current topic until its required work is done |
| Prerequisite | 0.15 | How many later topics wait for it |
| Deadline | 0.15 | Required work gains weight as time passes |
| Fit | 0.15 | Difficulty matches the expected level |
| Relevance | 0.10 | How relevant the topic is to the goal |
| Repetition | -0.30 | Share of the topic already planned |

The weights are judgement calls. No measurement supports them yet. They live in `Policy` under a version name that is saved with each plan, and any change needs a new version.

## Revision

Each practised question is revised after fixed gaps: 7 days for light revision, 3 and 10 for standard, 2, 7 and 21 for frequent. Revisions take at most half of a day at an even pace.

## Cost

Each placement scores every open question once, so one attempt costs about tasks times questions. The input is limited by the size of the question bank and the length of the plan. Timing has not been measured yet; that is part of phase 10.
