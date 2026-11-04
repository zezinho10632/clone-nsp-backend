-- Pedido do Douglas (04/11/2026): a conta Assistente (mesmo e-mail da V19) lê Dashboard, Série Histórica e relatórios.
-- Só telas de leitura (pacotes sem criar/editar/excluir); a Distribuição que ela já tem fica como está.
-- Busca por e-mail para respeitar o id de uma conta que já exista; se a conta não existe, nada é inserido.
INSERT INTO user_screen_access (user_id, screen, allowed)
SELECT u.id, s.screen, true
FROM users u CROSS JOIN (VALUES ('dashboard'), ('serie-historica')) AS s(screen)
WHERE u.email = 'assistente.bot@nsp.local'
ON CONFLICT (user_id, screen) DO UPDATE SET allowed = EXCLUDED.allowed;
