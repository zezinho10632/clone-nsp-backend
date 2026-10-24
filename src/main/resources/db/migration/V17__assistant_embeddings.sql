-- Vetores do manual do assistente (RAG). A chave é o hash do modelo + texto do trecho: mudar o manual gera trechos novos.
CREATE TABLE assistant_embeddings (
    content_hash VARCHAR(64) PRIMARY KEY,
    vector BYTEA NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
