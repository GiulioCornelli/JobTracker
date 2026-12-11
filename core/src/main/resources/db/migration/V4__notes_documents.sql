CREATE TABLE note (
    id         uuid PRIMARY KEY,
    project_id uuid        NOT NULL REFERENCES project (id) ON DELETE CASCADE,
    text       text        NOT NULL,
    author_id  uuid        NOT NULL REFERENCES actor (id),
    created_at timestamptz NOT NULL,
    version    bigint      NOT NULL
);

CREATE INDEX note_project_idx ON note (project_id, created_at DESC);

-- Le colonne file_* servono ai documenti FILE (Task 2.6): nullable qui, nessun ALTER dopo.
CREATE TABLE document (
    id           uuid PRIMARY KEY,
    project_id   uuid         NOT NULL REFERENCES project (id) ON DELETE CASCADE,
    type         varchar(10)  NOT NULL CHECK (type IN ('MARKDOWN', 'LINK', 'FILE')),
    title        varchar(200) NOT NULL,
    content      text,
    url          text,
    file_key     uuid,
    file_size    bigint,
    content_type varchar(255),
    file_status  varchar(20),
    author_id    uuid         NOT NULL REFERENCES actor (id),
    created_at   timestamptz  NOT NULL,
    version      bigint       NOT NULL
);

CREATE INDEX document_project_idx ON document (project_id, created_at DESC);
