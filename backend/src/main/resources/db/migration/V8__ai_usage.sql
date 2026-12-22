-- One row per call to the AI provider. The text sent and received is never stored.
CREATE TABLE ai_usage_records (
    id                    uuid PRIMARY KEY,
    user_id               uuid        REFERENCES users (id) ON DELETE SET NULL, -- The cost stays counted after an account is erased.
    feature               varchar(20) NOT NULL,
    prompt_version        varchar(40) NOT NULL,
    provider              varchar(40) NOT NULL,
    model                 varchar(80) NOT NULL,
    status                varchar(20) NOT NULL,
    input_tokens          integer     NOT NULL CHECK (input_tokens >= 0),
    output_tokens         integer     NOT NULL CHECK (output_tokens >= 0),
    estimated_cost_micros bigint      NOT NULL CHECK (estimated_cost_micros >= 0), -- Millionths of a US dollar.
    latency_ms            integer     NOT NULL CHECK (latency_ms >= 0),
    created_at            timestamptz NOT NULL
);
CREATE INDEX ai_usage_records_created_idx ON ai_usage_records (created_at);
CREATE INDEX ai_usage_records_user_idx ON ai_usage_records (user_id);
