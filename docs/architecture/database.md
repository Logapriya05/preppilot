# Database

PostgreSQL, changed only by the Flyway scripts in `backend/src/main/resources/db/migration`. A script that has been published is never edited; a change is a new script. The app refuses to start when the tables do not match the code.

Each line reads "one row on the left has any number of rows on the right". The label is the column that points back. A circle on the left means that the column may be empty.

```mermaid
erDiagram
    users ||--o{ password_reset_tokens : "user_id"
    users ||--o{ candidate_profiles : "user_id"
    users ||--o{ candidate_preferences : "user_id"
    users ||--o{ availability_rules : "user_id"
    users ||--o{ availability_exceptions : "user_id"
    users ||--o{ candidate_topic_ratings : "user_id"
    users ||--o{ plans : "user_id"
    users ||--o{ plan_versions : "created_by"
    users ||--o{ question_attempts : "user_id"
    users ||--o{ topic_mastery_snapshots : "user_id"
    users ||--o{ revision_items : "user_id"
    users ||--o{ rescheduling_events : "user_id"
    users |o--o{ ai_usage_records : "user_id"
    users ||--o{ assessments : "user_id"
    topics |o--o{ topics : "parent_id"
    topics ||--o{ topic_prerequisites : "topic_id"
    topics ||--o{ topic_prerequisites : "prerequisite_topic_id"
    topics ||--o{ question_topic_tags : "topic_id"
    topics ||--o{ candidate_topic_ratings : "topic_id"
    topics |o--o{ scheduled_tasks : "topic_id"
    topics ||--o{ topic_mastery_snapshots : "topic_id"
    topics |o--o{ assessments : "topic_id"
    questions |o--o{ questions : "prerequisite_question_id"
    questions ||--o{ question_topic_tags : "question_id"
    questions |o--o{ scheduled_tasks : "question_id"
    questions ||--o{ question_attempts : "question_id"
    questions ||--o{ revision_items : "question_id"
    questions ||--o{ assessment_items : "question_id"
    plans ||--o{ plan_versions : "plan_id"
    plans ||--o{ rescheduling_events : "plan_id"
    plan_versions |o--o{ plan_versions : "source_version_id"
    plan_versions ||--o{ scheduled_tasks : "plan_version_id"
    plan_versions ||--o{ rescheduling_events : "source_version_id"
    plan_versions |o--o{ rescheduling_events : "result_version_id"
    scheduled_tasks ||--o{ scheduling_decisions : "task_id"
    scheduled_tasks |o--o{ question_attempts : "task_id"
    scheduled_tasks |o--o{ assessments : "task_id"
    question_attempts ||--o{ revision_items : "source_attempt_id"
    revision_items ||--o{ revision_moves : "item_id"
    assessments |o--o{ question_attempts : "assessment_id"
    assessments ||--o{ assessment_items : "assessment_id"
    users |o--o{ audit_events : "actor_id"
```

The two session tables belong to Spring Session and are left out.

## Rules the database enforces

- One active plan per account, one active version per plan, one open review per question and one open test per account, with partial unique indexes.
- One attempt, plan update and test per request ID, so a repeated request cannot count twice.
- Known values for every status, and matching fields, such as a closing time exactly when a test is closed.
- Deleting an account deletes all its rows, except AI cost records and the change history, which lose the link to it.

## The changes so far

| Script | Adds | What to know |
| --- | --- | --- |
| V1 | Accounts and sessions | |
| V2 | Goal, hours, preferences, password reset | |
| V3, V4 | Topics and questions, then the first 65 questions | V4 is content. Later edits go through the admin pages |
| V5 | Plans, versions, tasks, reasons | |
| V6 | Attempts, estimates, revision | Attempts and estimates are only ever added |
| V7 | Plan updates | |
| V8 | AI cost records | |
| V9 | Timed tests | |
| V10 | Change history, breaks, skip reasons, question limits and links, start of an attempt, confidence in tests | New columns are empty or have a default, so existing rows stay valid. Accounts from before have no history |
| V11 | Links from the starter questions to similar LeetCode problems | Only fills empty links, so links that an admin set stay |
| V12 | A priority for each question, and 741 linked LeetCode problems | Questions that were there before become MUST, so plans keep them. A problem that an admin already added is skipped |

There are no scripts that go back. To undo a change, restore the backup from before the update.

## Rights

With free hosting, the app signs in as `preppilot_app`, which can read and write rows but cannot create, change or drop tables. It can add to the change history but not alter it. Only the scripts at startup run as the owner. On a computer with Docker one account does both, because that database is a throwaway.
