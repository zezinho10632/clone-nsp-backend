-- 13/11/2026: dispositivos conectados. Cada login abre uma sessão, que guarda o aparelho (id do navegador, User-Agent
-- e IP) e pode ser encerrada sozinha. O refresh continua de uso único, agora ligado à sessão; o access carrega o id dela.
CREATE TABLE user_sessions (
    id                  uuid         PRIMARY KEY,
    user_id             uuid         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    -- Id aleatório guardado no navegador (não é impressão digital): junta os logins feitos no mesmo aparelho.
    device_id           varchar(64),
    user_agent          varchar(512),
    ip                  varchar(64),
    created_at          timestamptz  NOT NULL,
    -- Login ou última renovação.
    last_seen_at        timestamptz  NOT NULL,
    -- Sem uso até aqui, a sessão cai (validade do refresh em vigor).
    idle_expires_at     timestamptz  NOT NULL,
    -- Teto: mesmo em uso, depois daqui pede login de novo.
    absolute_expires_at timestamptz  NOT NULL,
    revoked_at          timestamptz,
    revoked_by          uuid,
    revoke_reason       varchar(30),
    CONSTRAINT ck_user_sessions_revoke_reason CHECK (revoke_reason IS NULL OR revoke_reason IN
        ('SIGN_OUT', 'REVOKED_BY_USER', 'REVOKED_BY_ADMIN', 'PASSWORD_CHANGE', 'ACCOUNT_DEACTIVATED'))
);
CREATE INDEX ix_user_sessions_user ON user_sessions (user_id);
CREATE INDEX ix_user_sessions_live ON user_sessions (idle_expires_at) WHERE revoked_at IS NULL;

ALTER TABLE refresh_tokens ADD COLUMN session_id uuid REFERENCES user_sessions (id) ON DELETE CASCADE;
CREATE INDEX ix_refresh_tokens_session ON refresh_tokens (session_id);

-- Quem estava logado antes desta versão continua logado: cada refresh ainda vivo ganha uma sessão sem aparelho
-- identificado (User-Agent e IP entram na próxima renovação). O início real do login não era guardado, então o teto
-- de 30 dias conta da emissão do refresh atual. O id sai do jti para a migration ser determinística.
INSERT INTO user_sessions (id, user_id, created_at, last_seen_at, idle_expires_at, absolute_expires_at)
SELECT md5('session:' || jti::text)::uuid, user_id, created_at, created_at, expires_at, created_at + interval '30 days'
FROM refresh_tokens
WHERE revoked = false AND expires_at > now();

UPDATE refresh_tokens SET session_id = md5('session:' || jti::text)::uuid
WHERE revoked = false AND expires_at > now();

ALTER TABLE audit_logs DROP CONSTRAINT audit_logs_action_check;
ALTER TABLE audit_logs ADD CONSTRAINT audit_logs_action_check CHECK (action IN (
    'CREATE','INSERT','UPDATE','MODIFY','DELETE','REMOVE','ADD_PERMISSION','REMOVE_PERMISSION','CLOSE','REOPEN',
    'BATCH_CREATE','INSERT_BATCH','UPSERT_BATCH','PASSWORD_CHANGE','PROFILE_IMAGE_UPDATE','LOG',
    'XRAY_RUN','XRAY_READING','XRAY_FINDING','XRAY_REPORT','SURGERY_CREATE','SURGERY_UPDATE','MONITORING_EXPORT','BIRTH_CREATE','BIRTH_UPDATE',
    'BIRTH_EXPORT','SURGERY_EXPORT','LAUNCH_EXPORT','MONITORING_IMPORT','SESSION_REVOKE'
));
