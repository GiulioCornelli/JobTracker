CREATE TABLE actor (
    id            uuid PRIMARY KEY,
    kind          varchar(10)  NOT NULL CHECK (kind IN ('USER', 'AI')),
    name          varchar(100) NOT NULL UNIQUE,
    password_hash varchar(100),
    created_at    timestamptz  NOT NULL
);

-- Del token AI si conserva solo il jti, mai il token
CREATE TABLE ai_token (
    jti        uuid PRIMARY KEY,
    actor_id   uuid        NOT NULL REFERENCES actor (id),
    expires_at timestamptz NOT NULL,
    revoked_at timestamptz
);

CREATE INDEX ai_token_actor_idx ON ai_token (actor_id);
