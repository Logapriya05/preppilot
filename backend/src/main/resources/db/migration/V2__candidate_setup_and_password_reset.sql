CREATE TABLE password_reset_tokens (
    token_hash varchar(64) PRIMARY KEY,
    user_id    uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    expires_at timestamptz NOT NULL
);
CREATE INDEX password_reset_tokens_user_idx ON password_reset_tokens (user_id);

CREATE TABLE candidate_profiles (
    user_id          uuid PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    candidate_type   varchar(20) NOT NULL,
    experience_years int         NOT NULL,
    target_role      varchar(60) NOT NULL,
    target_company   varchar(80),
    language         varchar(30) NOT NULL,
    self_rated_level varchar(20) NOT NULL,
    interviewed_before boolean   NOT NULL,
    start_date       date        NOT NULL,
    target_date      date        NOT NULL,
    timezone         varchar(60) NOT NULL,
    updated_at       timestamptz NOT NULL,
    lock_version     bigint      NOT NULL,
    CONSTRAINT profiles_type_known CHECK (candidate_type IN ('FRESHER', 'EXPERIENCED')),
    CONSTRAINT profiles_level_known CHECK (self_rated_level IN ('BEGINNER', 'INTERMEDIATE', 'ADVANCED')),
    CONSTRAINT profiles_experience_range CHECK (experience_years BETWEEN 0 AND 50),
    CONSTRAINT profiles_dates_ordered CHECK (target_date >= start_date)
);

CREATE TABLE candidate_preferences (
    user_id                uuid PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    difficulty_policy      varchar(20) NOT NULL,
    revision_policy        varchar(20) NOT NULL,
    include_assessments    boolean     NOT NULL,
    daily_question_target  int         NOT NULL,
    max_hard_per_day       int         NOT NULL,
    policy_version         varchar(20) NOT NULL,
    updated_at             timestamptz NOT NULL,
    lock_version           bigint      NOT NULL,
    CONSTRAINT preferences_difficulty_known CHECK (difficulty_policy IN ('GENTLE', 'BALANCED', 'STRETCH')),
    CONSTRAINT preferences_revision_known CHECK (revision_policy IN ('LIGHT', 'STANDARD', 'FREQUENT')),
    CONSTRAINT preferences_question_range CHECK (daily_question_target BETWEEN 1 AND 20),
    CONSTRAINT preferences_hard_range CHECK (max_hard_per_day BETWEEN 0 AND daily_question_target)
);

-- weekday follows ISO 8601: 1 is Monday, 7 is Sunday.
CREATE TABLE availability_rules (
    user_id           uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    weekday           int  NOT NULL,
    available_minutes int  NOT NULL,
    PRIMARY KEY (user_id, weekday),
    CONSTRAINT rules_weekday_range CHECK (weekday BETWEEN 1 AND 7),
    CONSTRAINT rules_minutes_range CHECK (available_minutes BETWEEN 0 AND 1440)
);

-- An exception replaces the weekly rule on its date. Zero minutes is a day off.
CREATE TABLE availability_exceptions (
    id                uuid PRIMARY KEY,
    user_id           uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    date              date NOT NULL,
    available_minutes int  NOT NULL,
    reason            varchar(100),
    CONSTRAINT exceptions_one_per_date UNIQUE (user_id, date),
    CONSTRAINT exceptions_minutes_range CHECK (available_minutes BETWEEN 0 AND 1440)
);
