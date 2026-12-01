-- 01/12/2026 — pacote "monitoramento" da melhoria para o Douglas: a planilha do tablet ganha "Cargas feitas" (desfazer) e "Ensinar coluna",
-- no mesmo desenho da V36 (Cirurgia e Parto). Só estrutura nova; nenhum lançamento, distribuição ou aprovação existente muda.
--   1) lote de carga: o que cada carga criou ou atualizou e, nos atualizados, o registro anterior inteiro (jsonb), para desfazer;
--   2) colunas ensinadas: título da coluna numa aba META NN → pergunta (ou "ignore"), lembrado para as próximas planilhas.
-- LGPD: estas tabelas não vão para a auditoria; `previous` guarda a mesma linha que já está em monitoring_entries (só iniciais).

CREATE TABLE monitoring_import_batches (
    id uuid PRIMARY KEY,
    file_name varchar(255) NOT NULL,
    months jsonb NOT NULL DEFAULT '[]',                       -- [{competence, created, updated, unchanged, skipped}]
    created int NOT NULL DEFAULT 0, updated int NOT NULL DEFAULT 0, unchanged int NOT NULL DEFAULT 0, skipped int NOT NULL DEFAULT 0,
    loaded_by uuid NOT NULL, loaded_by_name varchar(160) NOT NULL, loaded_at timestamptz NOT NULL,
    undone_at timestamptz, undone_by uuid, undone_by_name varchar(160)
);
CREATE INDEX monitoring_import_batches_loaded_idx ON monitoring_import_batches (loaded_at DESC);

-- Sem FK para monitoring_entries: o lançamento pode deixar de existir depois e o desfazer conta como "já não existe".
CREATE TABLE monitoring_import_batch_items (
    batch_id uuid NOT NULL REFERENCES monitoring_import_batches(id) ON DELETE CASCADE,
    entry_id uuid NOT NULL,
    action varchar(10) NOT NULL CHECK (action IN ('created','updated')),
    competence char(7) NOT NULL,
    sector_id uuid NOT NULL,
    previous jsonb,                                           -- linha inteira de monitoring_entries antes do lote (só nos atualizados)
    saved_updated_at timestamptz NOT NULL,                    -- updatedAt do lançamento depois do lote: diferente hoje = mudou depois
    PRIMARY KEY (batch_id, entry_id),
    CONSTRAINT ck_monitoring_import_batch_items_previous CHECK ((action = 'created') = (previous IS NULL))
);
CREATE INDEX monitoring_import_batch_items_entry_idx ON monitoring_import_batch_items (entry_id);

CREATE TABLE monitoring_column_aliases (
    title_key varchar(300) PRIMARY KEY,                       -- "M06 " + título sem acento/caixa/pontuação (ImportColumnKey): a mesma coluna em outra aba é outra escolha
    target varchar(60) NOT NULL,                              -- "06:pergunta" ou 'ignore'
    title varchar(500) NOT NULL,                              -- título como estava no arquivo
    taught_by uuid, taught_by_name varchar(160) NOT NULL, taught_at timestamptz NOT NULL
);
