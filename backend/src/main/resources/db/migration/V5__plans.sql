CREATE TABLE plans (
    id           uuid PRIMARY KEY,
    user_id      uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    status       varchar(20) NOT NULL,
    created_at   timestamptz NOT NULL,
    lock_version bigint      NOT NULL,
    CONSTRAINT plans_status_known CHECK (status IN ('ACTIVE', 'ARCHIVED'))
);
CREATE INDEX plans_user_idx ON plans (user_id);
CREATE UNIQUE INDEX plans_one_active_per_user ON plans (user_id) WHERE status = 'ACTIVE';

CREATE TABLE plan_versions (
    id                uuid PRIMARY KEY,
    plan_id           uuid        NOT NULL REFERENCES plans (id) ON DELETE CASCADE,
    version_number    int         NOT NULL,
    source_version_id uuid        REFERENCES plan_versions (id),
    trigger           varchar(30) NOT NULL,
    algorithm_version varchar(40) NOT NULL,
    feasibility       varchar(30) NOT NULL,
    status            varchar(20) NOT NULL,
    starts_on         date        NOT NULL,
    ends_on           date        NOT NULL,
    input_snapshot    jsonb       NOT NULL,
    findings          jsonb       NOT NULL,
    available_minutes bigint      NOT NULL,
    required_minutes  bigint      NOT NULL,
    planned_minutes   bigint      NOT NULL,
    created_by        uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    created_at        timestamptz NOT NULL,
    lock_version      bigint      NOT NULL,
    CONSTRAINT versions_number_unique UNIQUE (plan_id, version_number),
    CONSTRAINT versions_number_positive CHECK (version_number > 0),
    CONSTRAINT versions_status_known CHECK (status IN ('ACTIVE', 'SUPERSEDED')),
    CONSTRAINT versions_never_infeasible CHECK (feasibility IN ('FEASIBLE', 'FEASIBLE_WITH_TRADEOFFS')),
    CONSTRAINT versions_dates_ordered CHECK (ends_on >= starts_on)
);
CREATE UNIQUE INDEX plan_versions_one_active ON plan_versions (plan_id) WHERE status = 'ACTIVE';

CREATE TABLE scheduled_tasks (
    id                uuid PRIMARY KEY,
    plan_version_id   uuid        NOT NULL REFERENCES plan_versions (id) ON DELETE CASCADE,
    date              date        NOT NULL,
    sequence          int         NOT NULL,
    task_type         varchar(20) NOT NULL,
    topic_id          varchar(60) REFERENCES topics (id),
    question_id       varchar(80) REFERENCES questions (id),
    estimated_minutes int         NOT NULL,
    status            varchar(20) NOT NULL,
    completed_at      timestamptz,
    pinned            boolean     NOT NULL,
    lock_version      bigint      NOT NULL,
    CONSTRAINT tasks_type_known CHECK (task_type IN ('LEARN', 'PRACTICE', 'REVISION', 'ASSESSMENT')),
    CONSTRAINT tasks_status_known CHECK (status IN ('PENDING', 'DONE', 'SKIPPED')),
    CONSTRAINT tasks_minutes_positive CHECK (estimated_minutes > 0),
    CONSTRAINT tasks_done_has_time CHECK ((status = 'DONE') = (completed_at IS NOT NULL)),
    CONSTRAINT tasks_subject_given CHECK (
        (task_type = 'ASSESSMENT')
        OR (task_type = 'LEARN' AND topic_id IS NOT NULL)
        OR (task_type IN ('PRACTICE', 'REVISION') AND topic_id IS NOT NULL AND question_id IS NOT NULL))
);
CREATE INDEX scheduled_tasks_version_date_idx ON scheduled_tasks (plan_version_id, date, sequence);
CREATE UNIQUE INDEX scheduled_tasks_practice_once ON scheduled_tasks (plan_version_id, question_id)
    WHERE task_type = 'PRACTICE';

-- Why each task was placed. Written once, with the task.
CREATE TABLE scheduling_decisions (
    task_id          uuid PRIMARY KEY REFERENCES scheduled_tasks (id) ON DELETE CASCADE,
    reason_codes     jsonb NOT NULL,
    score_components jsonb NOT NULL
);
