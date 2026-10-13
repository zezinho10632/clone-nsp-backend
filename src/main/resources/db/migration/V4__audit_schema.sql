CREATE TABLE audit_logs (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    user_email TEXT NOT NULL,
    user_name TEXT NOT NULL,
    period_month INTEGER CHECK (period_month BETWEEN 1 AND 12),
    period_year INTEGER CHECK (period_year BETWEEN 2000 AND 2100),
    sector_name TEXT,
    action VARCHAR(30) NOT NULL CHECK (action IN (
        'CREATE', 'INSERT', 'UPDATE', 'MODIFY', 'DELETE', 'REMOVE',
        'ADD_PERMISSION', 'REMOVE_PERMISSION', 'CLOSE', 'REOPEN',
        'BATCH_CREATE', 'INSERT_BATCH', 'UPSERT_BATCH',
        'PASSWORD_CHANGE', 'PROFILE_IMAGE_UPDATE', 'LOG'
    )),
    resource TEXT NOT NULL CHECK (btrim(resource) <> ''),
    details TEXT NOT NULL CHECK (btrim(details) <> ''),
    created_at TIMESTAMPTZ NOT NULL
);
-- Snapshots intencionais: nenhuma FK pode apagar a trilha em cascata.
CREATE INDEX ix_audit_logs_recent ON audit_logs (created_at DESC, id DESC);
CREATE INDEX ix_audit_logs_action ON audit_logs (action);
CREATE INDEX ix_audit_logs_resource ON audit_logs (resource);
CREATE INDEX ix_audit_logs_author ON audit_logs (user_email);
CREATE INDEX ix_audit_logs_sector_period ON audit_logs (sector_name, period_year, period_month);

CREATE FUNCTION reject_audit_log_mutation() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'A trilha de auditoria é imutável' USING ERRCODE = '23514';
END;
$$;
CREATE TRIGGER audit_logs_append_only
BEFORE UPDATE OR DELETE ON audit_logs
FOR EACH STATEMENT EXECUTE FUNCTION reject_audit_log_mutation();
