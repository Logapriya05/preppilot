# Scheduler

The engine in `com.preppilot.scheduler` is plain Java. The same input always gives the same schedule: there is no clock, random number or AI in it, and ties are broken by ID.

## Method

0. Compare the minutes on the calendar, after breaks, with the estimated work: required, wanted, revision and tests. The candidate sees these numbers before starting a plan.
1. Order the topics by prerequisite. A cycle is an error.
2. Work out what is required: learning each unfinished topic and a minimum number of questions in it. All other questions are optional.
3. Walk through the days. On each day, repeatedly pick the best task that is allowed and fits, until the day is full.
4. Even out the days. Up to 60 revisions move one or two days later, to a day that is at least 20 minutes lighter afterwards. Only revisions move, because nothing else waits for them, and each moves at most once. Pinned and overdue ones stay.
5. Check the result with `ScheduleValidator`, which shares no placement code with the engine. A violation is a bug, so the request fails and no plan is saved.

Three attempts are made in order, and the first that covers all required work wins:

| Attempt | Order of work | Spare time |
| --- | --- | --- |
| Even pace | Revisions, tests, then new work, spread to the deadline | 10% of each day |
| Required first | Required work, then everything else | 10% of each day |
| Required first, no spare | The same | None |

If none works, the plan is infeasible and the findings say how many minutes are missing.

## Which questions it gets

The engine plans every question in its input, so the input decides. It always holds the "must solve" questions. `SpareTime` then adds "should solve" ones, topic by topic and medium ones first, until 65% of the time or of the daily question limit is spoken for. 65% is a judgement call: at 75% some plans over 180 days had to leave work out. `SpareTimeIntegrationTest` checks 24 calendars from 7 to 180 days: the added questions never push out a must-solve one and never cause a new warning. "Extra practice" is never planned.

## Hard constraints

- No day goes over its study minutes, daily question limit or hard question limit.
- A topic starts only after its prerequisites are learned and practised.
- A question is practised once, and only after every topic it is tagged with has been learned.
- Pinned tasks stay on their day. If that is impossible, the engine says so instead of moving them.

## Soft constraints

These are wishes. The engine follows them as far as the hard constraints allow, and a finding says when one was given up.

- Keep 10% of each day free. The last attempt drops this, with the finding `NO_SPARE_TIME`.
- Practise every question (`OPTIONAL_QUESTIONS_LEFT_OUT`), revise on time (`REVISIONS_LEFT_OUT`) and test every two weeks (`TESTS_LEFT_OUT`).
- Keep the pace even, raise the difficulty step by step and spread the load over the days.

Revisions do not count toward the daily question limit. This is why a long day can have free time while an optional question is left out.

## Priority

Among allowed tasks, the highest weighted sum wins. Every part lies between 0 and 1, so the sum lies between -0.3 and 1:

| Part | Weight | Meaning |
| --- | --- | --- |
| Weakness | 0.25 | How weak the topic is, from the rating and the results. 1 is weakest |
| Focus | 0.20 | 1 for the topic of the task before, until its required work is done, otherwise 0 |
| Prerequisite | 0.15 | How many later topics wait for this one, as a share. 0 for optional work |
| Deadline | 0.15 | Share of the plan's days that have passed. 0 for optional work |
| Fit | 0.15 | 1 when the difficulty is the expected one, 0 when it is two levels away. 1 for learning |
| Relevance | 0.10 | Meant for how relevant the topic is to the goal. Today it is the same for every topic, so it changes nothing |
| Repetition | -0.30 | Share of the topic's questions already planned |

A tie goes to the lower topic and question ID, so the order never depends on chance.

The weights are judgement calls. No measurement supports them yet. They live in `Policy` under a version name that is saved with each plan, and any change needs a new version.

## Revision

Each practised question is revised after fixed gaps: 7 days for light revision, 3 and 10 for standard, 2, 7 and 21 for frequent. Revisions take at most half of a day at an even pace.

## Reason codes

Codes are stored with each task and never change their meaning. A new meaning gets a new code. The algorithm version saved with the plan says which rules chose them.

| Code | Given when |
| --- | --- |
| `WEAK_TOPIC` | Weakness is 0.9 or more |
| `UNLOCKS_LATER_TOPICS` | Required work that other topics wait for |
| `COVERS_TOPIC` | Required work |
| `EXTRA_PRACTICE` | Optional work |
| `MATCHES_LEVEL` | Fit is 0.75 or more |
| `REVISION_DUE`, `REVISION_OVERDUE` | A revision, overdue from three days late |
| `EVENS_OUT_DAYS` | A revision that the last step moved to a lighter day (since version 2) |
| `REGULAR_TEST` | The test every two weeks |
| `PINNED` | The candidate fixed the day |

Changes in a plan update have their own codes: `UNCHANGED`, `MISSED`, `RECALL`, `NEEDS_WORK`, `GOING_WELL`, `TOPIC_FINISHED` and `MADE_TO_FIT`. The last one means that nothing happened to the task itself. The page counts those apart from the others.

## Versions

- `scheduler-v1`: without evening out.
- `scheduler-v2`: with it. New plans use this one. The first stays in the code, so that a plan saved under it can be worked out again.

## Cost

For each task it places, the engine scores every open question once. With `n` tasks, `q` questions and `p` prerequisite links, one attempt takes time in the order of `n × (q + p)`, and there are at most three attempts. Evening out looks at every task for each move, at most 60 times, so it grows with `n`. The validator walks through the tasks once. Memory grows with `n + q`. In measurements a 50-day plan takes 1.2 ms, and 180 days with 1,000 questions take 79 ms, see [performance](../performance.md).
