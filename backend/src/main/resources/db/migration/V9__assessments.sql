-- A timed test. Results are the candidate's own judgement, because no code is run.
CREATE TABLE assessments (
    id                uuid PRIMARY KEY,
    user_id           uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    request_id        uuid        NOT NULL,
    task_id           uuid        REFERENCES scheduled_tasks (id) ON DELETE SET NULL,
    type              varchar(20) NOT NULL,
    topic_id          varchar(60) REFERENCES topics (id),
    status            varchar(20) NOT NULL,
    selection_version varchar(40) NOT NULL,
    minutes           int         NOT NULL,
    started_at        timestamptz NOT NULL,
    ends_at           timestamptz NOT NULL,
    closed_at         timestamptz,
    CONSTRAINT assessments_once_per_request UNIQUE (user_id, request_id),
    CONSTRAINT assessments_type_known CHECK (type IN ('DIAGNOSTIC', 'TOPIC', 'MIXED')),
    CONSTRAINT assessments_topic_when_topic CHECK ((type = 'TOPIC') = (topic_id IS NOT NULL)),
    CONSTRAINT assessments_status_known CHECK (status IN ('OPEN', 'SUBMITTED', 'EXPIRED')),
    CONSTRAINT assessments_closed_has_time CHECK ((status = 'OPEN') = (closed_at IS NULL)),
    CONSTRAINT assessments_minutes_range CHECK (minutes BETWEEN 15 AND 180)
);
CREATE UNIQUE INDEX assessments_one_open_per_user ON assessments (user_id) WHERE status = 'OPEN';
CREATE INDEX assessments_user_time_idx ON assessments (user_id, started_at);

CREATE TABLE assessment_items (
    id              uuid PRIMARY KEY,
    assessment_id   uuid        NOT NULL REFERENCES assessments (id) ON DELETE CASCADE,
    position        int         NOT NULL,
    question_id     varchar(80) NOT NULL REFERENCES questions (id),
    solved          boolean, -- Null until answered.
    elapsed_seconds int,
    CONSTRAINT items_one_per_position UNIQUE (assessment_id, position),
    CONSTRAINT items_question_once UNIQUE (assessment_id, question_id),
    CONSTRAINT items_time_range CHECK (elapsed_seconds BETWEEN 1 AND 21600),
    CONSTRAINT items_time_when_answered CHECK ((solved IS NULL) = (elapsed_seconds IS NULL))
);

ALTER TABLE question_attempts ADD COLUMN assessment_id uuid REFERENCES assessments (id) ON DELETE SET NULL;
CREATE INDEX attempts_assessment_idx ON question_attempts (assessment_id) WHERE assessment_id IS NOT NULL;
