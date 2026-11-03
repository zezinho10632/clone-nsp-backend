-- Contas autorizadas pelo Zezinho em 03/11/2026; somente hashes BCrypt fornecidos.
INSERT INTO users (id, name, email, role, active, password_hash, created_at, updated_at, created_by)
VALUES
    ('13efa730-3d29-4a5c-ad15-499229e41d16', 'Assistente (bot do grupo)', 'assistente.bot@nsp.local',
     'COLLABORATOR', true, '$2a$10$rbHfb4j5kFpToJ150CP0A.uuPVIdjpa3yIIc/keU14qAv1TfkHsKW', now(), now(), NULL),
    ('5d5af38d-d0ab-4f5d-97ec-27f0e5a85c6d', 'Zezinho (admin)', 'zezinho@nsp.local',
     'ADMIN', true, '$2a$10$vKvqg/tBdSWXCNpbgz/Ur.gQ6M1lbd48hd87S2zG7V9HDOLUlUbCi', now(), now(), NULL)
ON CONFLICT (email) DO UPDATE
SET password_hash = EXCLUDED.password_hash, active = true, updated_at = now();

-- Sobrescreve também os acessos herdados: o bot pode abrir somente Distribuição.
-- Busca por e-mail para respeitar o id de uma conta que já exista.
INSERT INTO user_screen_access (user_id, screen, allowed)
SELECT u.id, r.screen, r.screen = 'distribuicao'
FROM users u CROSS JOIN role_screen_access r
WHERE u.email = 'assistente.bot@nsp.local' AND r.role = 'COLLABORATOR'
ON CONFLICT (user_id, screen) DO UPDATE SET allowed = EXCLUDED.allowed;
