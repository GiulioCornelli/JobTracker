CREATE TABLE project (
    id          uuid PRIMARY KEY,
    name        varchar(200) NOT NULL,
    description text,
    status      varchar(20)  NOT NULL CHECK (status IN ('IDEA', 'IN_PROGRESS', 'PAUSED', 'DONE')),
    priority    varchar(10)  NOT NULL CHECK (priority IN ('HIGH', 'MEDIUM', 'LOW')),
    owner_id    uuid         NOT NULL REFERENCES actor (id),
    created_by  uuid         NOT NULL REFERENCES actor (id),
    created_at  timestamptz  NOT NULL,
    version     bigint       NOT NULL
);

CREATE TABLE objective (
    id          uuid PRIMARY KEY,
    project_id  uuid         NOT NULL REFERENCES project (id) ON DELETE CASCADE,
    title       varchar(200) NOT NULL,
    description text,
    priority    varchar(10)  NOT NULL CHECK (priority IN ('HIGH', 'MEDIUM', 'LOW')),
    done        boolean      NOT NULL,
    author_id   uuid         NOT NULL REFERENCES actor (id),
    created_at  timestamptz  NOT NULL,
    version     bigint       NOT NULL
);

CREATE INDEX objective_project_idx ON objective (project_id);

-- Nessuna FK su project_id: lo storico di un progetto cancellato si cancella esplicitamente (ActionGate).
CREATE TABLE history_entry (
    id          uuid PRIMARY KEY,
    project_id  uuid        NOT NULL,
    actor_id    uuid        NOT NULL REFERENCES actor (id),
    approved_by uuid REFERENCES actor (id),
    action      varchar(30) NOT NULL,
    target_type varchar(30) NOT NULL,
    target_id   uuid        NOT NULL,
    before      jsonb,
    after       jsonb,
    created_at  timestamptz NOT NULL
);

CREATE INDEX history_entry_project_idx ON history_entry (project_id, created_at DESC);
