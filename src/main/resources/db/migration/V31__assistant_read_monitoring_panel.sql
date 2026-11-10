-- Pedido do Douglas (10/11/2026, opção "B"): a conta Assistente (mesmo e-mail da V19) lê o Painel do Monitoramento.
-- Só leitura: a tela 'monitoramento-painel-leitura' traz apenas MONITORING_PANEL_VIEW (a tela 'monitoramento-painel' traz também
-- criar/editar/excluir lançamento e não é concedida). Busca por e-mail; se a conta não existe, nada é inserido. Idempotente.
ALTER TABLE role_screen_access DROP CONSTRAINT IF EXISTS role_screen_access_screen_check;
ALTER TABLE role_screen_access ADD CONSTRAINT role_screen_access_screen_check CHECK (screen IN ('dashboard', 'serie-historica', 'cadastros', 'indicadores', 'notificacoes', 'changelog', 'carregar-planilha', 'auditoria', 'raio-x', 'usuarios', 'acessos', 'monitoramento-painel', 'monitoramento-painel-leitura', 'campos-metas', 'distribuicao', 'meu-monitoramento', 'cirurgia-central', 'cirurgia-lancamentos', 'parto-central', 'parto-lancamentos'));
ALTER TABLE user_screen_access DROP CONSTRAINT IF EXISTS user_screen_access_screen_check;
ALTER TABLE user_screen_access ADD CONSTRAINT user_screen_access_screen_check CHECK (screen IN ('dashboard', 'serie-historica', 'cadastros', 'indicadores', 'notificacoes', 'changelog', 'carregar-planilha', 'auditoria', 'raio-x', 'usuarios', 'acessos', 'monitoramento-painel', 'monitoramento-painel-leitura', 'campos-metas', 'distribuicao', 'meu-monitoramento', 'cirurgia-central', 'cirurgia-lancamentos', 'parto-central', 'parto-lancamentos'));

INSERT INTO user_screen_access (user_id, screen, allowed)
SELECT u.id, 'monitoramento-painel-leitura', true
FROM users u
WHERE u.email = 'assistente.bot@nsp.local'
ON CONFLICT (user_id, screen) DO UPDATE SET allowed = EXCLUDED.allowed;
