-- Raio-X: snapshots históricos independentes da exclusão de setores/períodos/usuários.
CREATE TABLE xray_runs (
    id uuid PRIMARY KEY,
    run_seq bigint GENERATED ALWAYS AS IDENTITY UNIQUE,
    created_at timestamptz NOT NULL,
    user_email text NOT NULL,
    user_name text NOT NULL,
    scope jsonb NOT NULL,
    scope_key text NOT NULL,
    scope_label text NOT NULL,
    months jsonb NOT NULL,
    not_loaded jsonb NOT NULL,
    units jsonb NOT NULL,
    metrics jsonb NOT NULL,
    panorama jsonb NOT NULL,
    priorities jsonb NOT NULL,
    narrative jsonb NOT NULL,
    narrative_source varchar(10) NOT NULL CHECK (narrative_source IN ('ia', 'regras')),
    narrative_model varchar(60),
    narrative_at timestamptz NOT NULL,
    narrative_by text NOT NULL,
    duration_ms bigint NOT NULL CHECK (duration_ms >= 0)
);
CREATE INDEX ix_xray_runs_scope_key ON xray_runs(scope_key, run_seq DESC);
CREATE INDEX ix_xray_runs_recent ON xray_runs(run_seq DESC);
CREATE TABLE xray_findings (
    id uuid PRIMARY KEY,
    run_id uuid NOT NULL REFERENCES xray_runs(id),
    ordinal integer NOT NULL,
    fp text NOT NULL,
    dimension varchar(20) NOT NULL CHECK (dimension IN ('consistencia', 'desempenho', 'problemas')),
    severity varchar(10) NOT NULL CHECK (severity IN ('critica','alta','media','baixa','positivo')),
    code text NOT NULL,
    sector_id uuid,
    sector text,
    indicator text,
    period text,
    title text NOT NULL,
    detail text NOT NULL,
    evidence jsonb,
    reopened boolean NOT NULL DEFAULT false,
    UNIQUE (run_id, fp),
    UNIQUE (run_id, ordinal)
);
CREATE INDEX ix_xray_findings_run_id ON xray_findings(run_id, ordinal);
CREATE INDEX ix_xray_findings_fp ON xray_findings(fp);
CREATE TABLE xray_tracks (
    id uuid PRIMARY KEY,
    fp text NOT NULL UNIQUE,
    first_seen timestamptz NOT NULL,
    first_run uuid NOT NULL REFERENCES xray_runs(id),
    last_run uuid NOT NULL REFERENCES xray_runs(id),
    seen integer NOT NULL CHECK (seen >= 1),
    status varchar(20) NOT NULL CHECK (status IN ('aberto','em_analise','resolvido','justificado')),
    updated_at timestamptz,
    updated_by text,
    note text
);
CREATE TABLE xray_events (
    id uuid PRIMARY KEY,
    event_seq bigint GENERATED ALWAYS AS IDENTITY UNIQUE,
    ts timestamptz NOT NULL,
    kind varchar(20) NOT NULL CHECK (kind IN ('execucao','tratamento','reabertura','leitura','relatorio')),
    run_id uuid REFERENCES xray_runs(id),
    finding_id uuid REFERENCES xray_findings(id),
    fp text,
    user_email text NOT NULL,
    user_name text NOT NULL,
    status_from varchar(20),
    status_to varchar(20),
    note text,
    detail text
);
CREATE INDEX ix_xray_events_run_id ON xray_events(run_id, event_seq DESC);
CREATE INDEX ix_xray_events_fp ON xray_events(fp, event_seq DESC);
CREATE INDEX ix_xray_events_kind ON xray_events(kind, event_seq DESC);

INSERT INTO permissions(id, name, description, active, sort_order)
VALUES ('ad6bbe5f-ff90-43d0-8b65-28e686ce0f30','XRAY_MANAGE','Raio-X dos indicadores (administrador)',true,67);
INSERT INTO role_permissions(role, permission_id)
VALUES ('ADMIN','ad6bbe5f-ff90-43d0-8b65-28e686ce0f30');

ALTER TABLE audit_logs DROP CONSTRAINT audit_logs_action_check;
ALTER TABLE audit_logs ADD CONSTRAINT audit_logs_action_check CHECK (action IN (
    'CREATE','INSERT','UPDATE','MODIFY','DELETE','REMOVE','ADD_PERMISSION','REMOVE_PERMISSION','CLOSE','REOPEN',
    'BATCH_CREATE','INSERT_BATCH','UPSERT_BATCH','PASSWORD_CHANGE','PROFILE_IMAGE_UPDATE','LOG',
    'XRAY_RUN','XRAY_READING','XRAY_FINDING','XRAY_REPORT'
));
