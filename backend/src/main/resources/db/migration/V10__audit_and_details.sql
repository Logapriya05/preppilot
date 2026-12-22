-- What was changed and by whom. Rows are only ever added. They hold IDs but no names, emails or text, and they stay
-- when an account is erased, without the link to it.
CREATE TABLE audit_events (
    id         uuid PRIMARY KEY,
    actor_id   uuid         REFERENCES users (id) ON DELETE SET NULL,
    action     varchar(30)  NOT NULL,
    subject    varchar(100) NOT NULL,
    created_at timestamptz  NOT NULL
);
CREATE INDEX audit_events_created_idx ON audit_events (created_at);
CREATE INDEX audit_events_actor_idx ON audit_events (actor_id);

ALTER TABLE candidate_preferences
    ADD COLUMN break_minutes_per_hour int NOT NULL DEFAULT 0,
    ADD CONSTRAINT preferences_break_range CHECK (break_minutes_per_hour BETWEEN 0 AND 20);

ALTER TABLE questions
    ADD COLUMN input_limits varchar(1000),
    ADD COLUMN editorial_url varchar(500),
    ADD COLUMN prerequisite_question_id varchar(80) REFERENCES questions (id),
    ADD CONSTRAINT questions_not_own_prerequisite CHECK (prerequisite_question_id <> id);

ALTER TABLE scheduled_tasks
    ADD COLUMN skip_reason varchar(20),
    ADD CONSTRAINT tasks_skip_reason_known CHECK (skip_reason IN ('NO_TIME', 'TOO_HARD', 'KNOWN_ALREADY', 'OTHER')),
    ADD CONSTRAINT tasks_skip_reason_when_skipped CHECK (skip_reason IS NULL OR status = 'SKIPPED');

ALTER TABLE question_attempts
    ADD COLUMN started_at timestamptz,
    ADD COLUMN solution_seen boolean NOT NULL DEFAULT false,
    ADD CONSTRAINT attempts_started_first CHECK (started_at <= attempted_at),
    ADD CONSTRAINT attempts_alone_without_solution CHECK (outcome <> 'INDEPENDENT' OR NOT solution_seen);

ALTER TABLE assessment_items
    ADD COLUMN confidence int,
    ADD CONSTRAINT items_confidence_range CHECK (confidence BETWEEN 1 AND 5);
