-- 13/11/2026: detecção de reuso do refresh. O refresh é de uso único; quando um já trocado reaparece depois da
-- tolerância, alguém guardou uma cópia e a sessão inteira é encerrada. Para isso é preciso saber QUANDO ele foi trocado.
ALTER TABLE refresh_tokens ADD COLUMN rotated_at timestamptz;

-- Os já trocados ganham a hora real da troca: é a emissão do refresh seguinte da mesma sessão. O último refresh de
-- uma sessão encerrada não foi trocado (foi invalidado junto com ela) e fica sem data, como os anteriores à V33.
UPDATE refresh_tokens t
SET rotated_at = (
    SELECT min(n.created_at) FROM refresh_tokens n
    WHERE n.session_id = t.session_id AND n.created_at > t.created_at
)
WHERE t.revoked = true AND t.session_id IS NOT NULL;

ALTER TABLE user_sessions DROP CONSTRAINT ck_user_sessions_revoke_reason;
ALTER TABLE user_sessions ADD CONSTRAINT ck_user_sessions_revoke_reason CHECK (revoke_reason IS NULL OR revoke_reason IN
    ('SIGN_OUT', 'REVOKED_BY_USER', 'REVOKED_BY_ADMIN', 'PASSWORD_CHANGE', 'ACCOUNT_DEACTIVATED', 'TOKEN_REUSE'));
