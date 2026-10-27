-- Reunião de 26/10/2026: o administrador quer saber se a pessoa realmente entrou no sistema.
-- Gravado no login e a cada renovação da sessão (enquanto a tela está aberta).
ALTER TABLE users ADD COLUMN last_access_at timestamptz;
