-- Attempts are only ever added. A correction is a newer attempt.
CREATE TABLE question_attempts (
    id              uuid PRIMARY KEY,
    user_id         uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    question_id     varchar(80) NOT NULL REFERENCES questions (id),
    task_id         uuid        REFERENCES scheduled_tasks (id) ON DELETE SET NULL,
    request_id      uuid        NOT NULL,
    outcome         varchar(20) NOT NULL,
    elapsed_seconds int,
    hints_used      int         NOT NULL,
    confidence      int,
    language        varchar(40),
    mistake         varchar(30),
    note            varchar(1000),
    attempted_at    timestamptz NOT NULL,
    CONSTRAINT attempts_once_per_request UNIQUE (user_id, request_id),
    CONSTRAINT attempts_outcome_known CHECK (
        outcome IN ('INDEPENDENT', 'HINT_ASSISTED', 'EDITORIAL_ASSISTED', 'UNSOLVED', 'ABANDONED')),
    CONSTRAINT attempts_time_range CHECK (elapsed_seconds BETWEEN 1 AND 21600),
    CONSTRAINT attempts_hints_range CHECK (hints_used BETWEEN 0 AND 20),
    CONSTRAINT attempts_alone_without_hints CHECK (outcome <> 'INDEPENDENT' OR hints_used = 0),
    CONSTRAINT attempts_confidence_range CHECK (confidence BETWEEN 1 AND 5)
);
CREATE INDEX attempts_user_time_idx ON question_attempts (user_id, attempted_at);
CREATE INDEX attempts_user_question_idx ON question_attempts (user_id, question_id);

CREATE TABLE topic_mastery_snapshots (
    id            uuid PRIMARY KEY,
    user_id       uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    topic_id      varchar(60) NOT NULL REFERENCES topics (id),
    score         int         NOT NULL,
    confidence    varchar(20) NOT NULL,
    sample_size   int         NOT NULL,
    model_version varchar(40) NOT NULL,
    calculated_at timestamptz NOT NULL,
    CONSTRAINT mastery_score_range CHECK (score BETWEEN 0 AND 100),
    CONSTRAINT mastery_sample_positive CHECK (sample_size > 0)
);
CREATE INDEX mastery_user_topic_idx ON topic_mastery_snapshots (user_id, topic_id, calculated_at);

-- One row is one planned review. Recording it closes the row and opens the next one, so history is kept.
CREATE TABLE revision_items (
    id                uuid PRIMARY KEY,
    user_id           uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    question_id       varchar(80) NOT NULL REFERENCES questions (id),
    source_attempt_id uuid        NOT NULL REFERENCES question_attempts (id) ON DELETE CASCADE,
    due_on            date        NOT NULL,
    interval_days     int         NOT NULL,
    status            varchar(20) NOT NULL,
    result            varchar(20),
    policy_version    varchar(40) NOT NULL,
    created_at        timestamptz NOT NULL,
    closed_at         timestamptz,
    lock_version      bigint      NOT NULL,
    CONSTRAINT revision_status_known CHECK (status IN ('ACTIVE', 'DONE', 'REPLACED')),
    CONSTRAINT revision_result_known CHECK (result IN ('AGAIN', 'HARD', 'GOOD', 'EASY')),
    CONSTRAINT revision_result_when_done CHECK ((status = 'DONE') = (result IS NOT NULL)),
    CONSTRAINT revision_interval_range CHECK (interval_days BETWEEN 1 AND 60)
);
CREATE UNIQUE INDEX revision_one_active_per_question ON revision_items (user_id, question_id) WHERE status = 'ACTIVE';
CREATE INDEX revision_user_due_idx ON revision_items (user_id, status, due_on);

CREATE TABLE revision_moves (
    id       uuid PRIMARY KEY,
    item_id  uuid         NOT NULL REFERENCES revision_items (id) ON DELETE CASCADE,
    from_day date         NOT NULL,
    to_day   date         NOT NULL,
    reason   varchar(200) NOT NULL,
    moved_at timestamptz  NOT NULL
);
CREATE INDEX revision_moves_item_idx ON revision_moves (item_id);
