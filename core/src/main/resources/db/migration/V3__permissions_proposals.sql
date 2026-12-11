-- Le azioni senza riga valgono ON_APPROVAL (default applicato dal codice).
CREATE TABLE permission (
    action varchar(30) PRIMARY KEY,
    level  varchar(20) NOT NULL CHECK (level IN ('ALLOWED', 'ON_APPROVAL', 'FORBIDDEN'))
);

INSERT INTO permission (action, level) VALUES
    ('OBJECTIVE_TOGGLE', 'ALLOWED'),
    ('NOTE_CREATE', 'ALLOWED'),
    ('OBJECTIVE_EDIT_OWN', 'ALLOWED'),
    ('PROJECT_EDIT', 'ON_APPROVAL'),
    ('OBJECTIVE_EDIT_OTHERS', 'ON_APPROVAL'),
    ('OBJECTIVE_CREATE', 'ON_APPROVAL'),
    ('OBJECTIVE_DELETE', 'ON_APPROVAL'),
    ('PROJECT_DELETE', 'FORBIDDEN');

-- Nessuna FK su project_id (come lo storico): le proposte del progetto cancellato diventano SUPERSEDED.
CREATE TABLE proposal (
    id             uuid PRIMARY KEY,
    actor_id       uuid        NOT NULL REFERENCES actor (id),
    action         varchar(30) NOT NULL,
    project_id     uuid,
    target_type    varchar(30) NOT NULL,
    target_id      uuid,
    target_version bigint,
    command_type   varchar(200) NOT NULL,
    command        jsonb       NOT NULL,
    before         jsonb,
    status         varchar(20) NOT NULL CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'SUPERSEDED')),
    created_at     timestamptz NOT NULL,
    decided_at     timestamptz,
    decided_by     uuid REFERENCES actor (id)
);

CREATE INDEX proposal_status_idx ON proposal (status, created_at DESC);
CREATE INDEX proposal_target_idx ON proposal (target_type, target_id) WHERE status = 'PENDING';
