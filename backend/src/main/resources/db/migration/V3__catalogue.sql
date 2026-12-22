-- Topics and questions use readable, permanent text IDs. See decision 13.
CREATE TABLE topics (
    id            varchar(60)  PRIMARY KEY,
    parent_id     varchar(60)  REFERENCES topics (id),
    name          varchar(80)  NOT NULL UNIQUE,
    description   varchar(500) NOT NULL,
    learn_minutes int          NOT NULL,
    position      int          NOT NULL,
    active        boolean      NOT NULL,
    lock_version  bigint       NOT NULL DEFAULT 0,
    CONSTRAINT topics_id_format CHECK (id ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    CONSTRAINT topics_not_own_parent CHECK (parent_id <> id),
    CONSTRAINT topics_learn_range CHECK (learn_minutes BETWEEN 5 AND 240)
);

CREATE TABLE topic_prerequisites (
    topic_id              varchar(60) NOT NULL REFERENCES topics (id),
    prerequisite_topic_id varchar(60) NOT NULL REFERENCES topics (id),
    PRIMARY KEY (topic_id, prerequisite_topic_id),
    CONSTRAINT prerequisites_not_self CHECK (topic_id <> prerequisite_topic_id)
);

CREATE TABLE questions (
    id                varchar(80)   PRIMARY KEY,
    title             varchar(120)  NOT NULL,
    normalized_title  varchar(120)  NOT NULL,
    statement         varchar(4000) NOT NULL,
    difficulty        varchar(10)   NOT NULL,
    pattern           varchar(80)   NOT NULL,
    hints             jsonb         NOT NULL,
    estimated_minutes int           NOT NULL,
    review_minutes    int           NOT NULL,
    source_type       varchar(20)   NOT NULL,
    source_url        varchar(500),
    attribution       varchar(200)  NOT NULL,
    licence           varchar(200)  NOT NULL,
    verified_on       date          NOT NULL,
    status            varchar(10)   NOT NULL,
    content_version   int           NOT NULL,
    updated_by        uuid,
    updated_at        timestamptz   NOT NULL,
    lock_version      bigint        NOT NULL DEFAULT 0,
    CONSTRAINT questions_id_format CHECK (id ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    CONSTRAINT questions_difficulty_known CHECK (difficulty IN ('EASY', 'MEDIUM', 'HARD')),
    CONSTRAINT questions_status_known CHECK (status IN ('DRAFT', 'ACTIVE', 'ARCHIVED')),
    CONSTRAINT questions_minutes_range CHECK (estimated_minutes BETWEEN 5 AND 240 AND review_minutes BETWEEN 1 AND 120),
    CONSTRAINT questions_source_known CHECK (source_type IN ('ORIGINAL', 'EXTERNAL')),
    CONSTRAINT questions_external_has_url CHECK (source_type = 'ORIGINAL' OR source_url IS NOT NULL)
);
CREATE INDEX questions_status_difficulty_idx ON questions (status, difficulty);
CREATE UNIQUE INDEX questions_source_url_unique ON questions (source_url) WHERE status <> 'ARCHIVED';
CREATE UNIQUE INDEX questions_title_unique ON questions (normalized_title) WHERE status <> 'ARCHIVED';

-- position 0 is the question's main topic.
CREATE TABLE question_topic_tags (
    question_id varchar(80) NOT NULL REFERENCES questions (id),
    topic_id    varchar(60) NOT NULL REFERENCES topics (id),
    position    int         NOT NULL,
    PRIMARY KEY (question_id, topic_id)
);
CREATE INDEX question_topic_tags_topic_idx ON question_topic_tags (topic_id);

-- How a candidate rates themselves on a topic. No row means the topic is new to them.
CREATE TABLE candidate_topic_ratings (
    user_id  uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    topic_id varchar(60) NOT NULL REFERENCES topics (id),
    rating   varchar(20) NOT NULL,
    PRIMARY KEY (user_id, topic_id),
    CONSTRAINT ratings_known CHECK (rating IN ('WEAK', 'COMFORTABLE', 'COMPLETED'))
);
