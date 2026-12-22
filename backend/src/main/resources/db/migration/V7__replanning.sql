-- One row is one proposed change to a plan and what became of it.
CREATE TABLE rescheduling_events (
    id                uuid PRIMARY KEY,
    user_id           uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    plan_id           uuid        NOT NULL REFERENCES plans (id) ON DELETE CASCADE,
    source_version_id uuid        NOT NULL REFERENCES plan_versions (id) ON DELETE CASCADE,
    result_version_id uuid        REFERENCES plan_versions (id) ON DELETE CASCADE,
    request_id        uuid        NOT NULL,
    trigger           varchar(30) NOT NULL,
    algorithm_version varchar(40) NOT NULL,
    status            varchar(20) NOT NULL,
    feasibility       varchar(30) NOT NULL,
    input_snapshot    jsonb       NOT NULL,
    findings          jsonb       NOT NULL,
    summary           jsonb       NOT NULL,
    changes           jsonb       NOT NULL,
    created_at        timestamptz NOT NULL,
    decided_at        timestamptz,
    lock_version      bigint      NOT NULL,
    CONSTRAINT events_once_per_request UNIQUE (plan_id, request_id),
    CONSTRAINT events_status_known CHECK (status IN ('PROPOSED', 'ACCEPTED', 'REJECTED')),
    CONSTRAINT events_accepted_has_result CHECK ((status = 'ACCEPTED') = (result_version_id IS NOT NULL)),
    CONSTRAINT events_decided_has_time CHECK ((status = 'PROPOSED') = (decided_at IS NULL))
);
CREATE INDEX rescheduling_events_plan_idx ON rescheduling_events (plan_id, created_at);
CREATE UNIQUE INDEX rescheduling_events_one_result ON rescheduling_events (result_version_id);
