-- 01/12/2026 — Zezinho (migration autorizada): "Mandar este pedido ao NSP" no chat do assistente (decisão Q3 da auditoria).
-- Só estrutura e permissão: nenhum dado existente muda. Uma tabela de pedidos (texto puro: pergunta, tela e resumo da conversa;
-- sem anexo) e a permissão da tela "Pedidos ao NSP", exclusiva do ADMIN como as outras telas administrativas (ScreenCatalog
-- adminOnly: não tem linha em role/user_screen_access). Criar o pedido não precisa de permissão: qualquer pessoa logada usa o chat.
CREATE TABLE assistant_support_requests (
    id uuid PRIMARY KEY,
    requested_by uuid NOT NULL,
    requested_by_name varchar(160) NOT NULL,
    requested_at timestamptz NOT NULL,
    screen varchar(200),                                    -- nome da tela aberta (título da rota), não o caminho
    message varchar(2000) NOT NULL,                         -- o pedido, como a pessoa escreveu
    conversation text NOT NULL DEFAULT '',                  -- últimas mensagens, só texto
    status varchar(10) NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN','RESOLVED')),
    resolved_by uuid, resolved_by_name varchar(160), resolved_at timestamptz,
    CONSTRAINT ck_assistant_support_requests_resolved CHECK ((status = 'RESOLVED') = (resolved_at IS NOT NULL))
);
CREATE INDEX assistant_support_requests_status_idx ON assistant_support_requests (status, requested_at DESC);

INSERT INTO permissions VALUES ('7c1b7a4e-5a52-5d0e-9c1f-3a8a2f0f4d38', 'ASSISTANT_REQUEST_MANAGE', 'Acesso: ASSISTANT_REQUEST_MANAGE', true, 79);
INSERT INTO role_permissions SELECT 'ADMIN', id FROM permissions WHERE name = 'ASSISTANT_REQUEST_MANAGE';
