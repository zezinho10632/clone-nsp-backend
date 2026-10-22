-- A Central do monitoramento repetia o Painel (mesmos filtros, abas e tabelas) e não existe no
-- protótipo aprovado em 21/10/2026. Quem tinha a Central liberada passa a ter o Painel liberado,
-- para ninguém perder acesso; depois a tela e a permissão MONITORING_CENTRAL_VIEW saem.
UPDATE role_screen_access painel SET allowed = true
FROM role_screen_access central
WHERE central.role = painel.role AND central.screen = 'central' AND central.allowed
  AND painel.screen = 'monitoramento-painel';

INSERT INTO user_screen_access (user_id, screen, allowed)
SELECT user_id, 'monitoramento-painel', true FROM user_screen_access WHERE screen = 'central' AND allowed
ON CONFLICT (user_id, screen) DO UPDATE SET allowed = true;

DELETE FROM user_screen_access WHERE screen = 'central';
DELETE FROM role_screen_access WHERE screen = 'central';
DELETE FROM role_permissions WHERE permission_id IN (SELECT id FROM permissions WHERE name = 'MONITORING_CENTRAL_VIEW');
DELETE FROM permissions WHERE name = 'MONITORING_CENTRAL_VIEW';

ALTER TABLE role_screen_access DROP CONSTRAINT role_screen_access_screen_check;
ALTER TABLE role_screen_access ADD CONSTRAINT role_screen_access_screen_check CHECK (screen IN ('dashboard', 'serie-historica', 'cadastros', 'indicadores', 'notificacoes', 'changelog', 'carregar-planilha', 'auditoria', 'raio-x', 'usuarios', 'acessos', 'monitoramento-painel', 'campos-metas', 'distribuicao', 'meu-monitoramento', 'cirurgia-central', 'cirurgia-lancamentos'));
ALTER TABLE user_screen_access DROP CONSTRAINT user_screen_access_screen_check;
ALTER TABLE user_screen_access ADD CONSTRAINT user_screen_access_screen_check CHECK (screen IN ('dashboard', 'serie-historica', 'cadastros', 'indicadores', 'notificacoes', 'changelog', 'carregar-planilha', 'auditoria', 'raio-x', 'usuarios', 'acessos', 'monitoramento-painel', 'campos-metas', 'distribuicao', 'meu-monitoramento', 'cirurgia-central', 'cirurgia-lancamentos'));
