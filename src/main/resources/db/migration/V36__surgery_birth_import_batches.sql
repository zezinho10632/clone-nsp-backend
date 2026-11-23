-- 23/11/2026 — Zezinho (migration autorizada): cargas de planilha da Cirurgia Segura e do Parto Seguro.
-- Substitui as migrations que zeravam mês à mão (V22, V27, V28, V29, V30) por funções da tela:
--   1) lote de carga, para desfazer uma carga (o registro anterior de cada checklist atualizado fica guardado em jsonb);
--   2) screen_edited_at: checklist da planilha corrigido na tela depois; a recarga deixa de substituí-lo;
--   3) colunas ensinadas (título da coluna → pergunta ou "ignore");
--   4) apagar um mês pela tela (só ADMIN), com cópia dos registros apagados.
-- Nenhum checklist existente é alterado. Os checklists corrigidos na tela antes desta migration não ficam marcados:
-- não há nada gravado que diferencie a correção da tela de uma recarga.
-- LGPD: estas tabelas não vão para a auditoria; `previous`/`records` guardam a mesma linha que já está em surgery/birth_checklists.

ALTER TABLE surgery_checklists ADD COLUMN screen_edited_at timestamptz;
ALTER TABLE birth_checklists ADD COLUMN screen_edited_at timestamptz;

-- Cirurgia Segura ------------------------------------------------------------------------------------------------
CREATE TABLE surgery_import_batches (
    id uuid PRIMARY KEY,
    file_name varchar(255) NOT NULL,
    sector varchar(2) CHECK (sector IN ('HH','CC')),          -- filtro escolhido na carga; nulo = todos
    months jsonb NOT NULL DEFAULT '[]',                       -- [{competence, created, updated, unchanged, skipped}]
    created int NOT NULL DEFAULT 0, updated int NOT NULL DEFAULT 0, unchanged int NOT NULL DEFAULT 0, skipped int NOT NULL DEFAULT 0,
    loaded_by uuid NOT NULL, loaded_by_name varchar(160) NOT NULL, loaded_at timestamptz NOT NULL,
    undone_at timestamptz, undone_by uuid, undone_by_name varchar(160)
);
CREATE INDEX surgery_import_batches_loaded_idx ON surgery_import_batches (loaded_at DESC);
-- Sem FK para surgery_checklists: o checklist pode ser apagado depois (apagar mês) e o desfazer conta como "já não existe".
CREATE TABLE surgery_import_batch_items (
    batch_id uuid NOT NULL REFERENCES surgery_import_batches(id) ON DELETE CASCADE,
    checklist_id varchar(40) NOT NULL,
    action varchar(10) NOT NULL CHECK (action IN ('created','updated')),
    competence char(7) NOT NULL,
    previous jsonb,                                           -- linha inteira antes do lote (só nos atualizados)
    saved_updated_at timestamptz NOT NULL,                    -- updated_at depois do lote: diferente hoje = mudou depois
    PRIMARY KEY (batch_id, checklist_id),
    CONSTRAINT ck_surgery_import_batch_items_previous CHECK ((action = 'created') = (previous IS NULL))
);
CREATE INDEX surgery_import_batch_items_checklist_idx ON surgery_import_batch_items (checklist_id);
CREATE TABLE surgery_column_aliases (
    title_key varchar(300) PRIMARY KEY,                       -- título sem acento/caixa/pontuação (ImportColumnKey)
    target varchar(40) NOT NULL,                              -- chave da pergunta ou 'ignore'
    title varchar(500) NOT NULL,                              -- título como estava no arquivo
    taught_by uuid, taught_by_name varchar(160) NOT NULL, taught_at timestamptz NOT NULL
);
CREATE TABLE surgery_month_deletions (
    id uuid PRIMARY KEY,
    competence char(7) NOT NULL,
    sector varchar(2) CHECK (sector IN ('HH','CC')),          -- nulo = o mês inteiro
    deleted_count int NOT NULL,
    records jsonb NOT NULL,                                   -- cópia das linhas apagadas (to_jsonb), para recuperação manual
    deleted_by uuid NOT NULL, deleted_by_name varchar(160) NOT NULL, deleted_at timestamptz NOT NULL
);

-- Parto Seguro ---------------------------------------------------------------------------------------------------
CREATE TABLE birth_import_batches (
    id uuid PRIMARY KEY,
    file_name varchar(255) NOT NULL,
    months jsonb NOT NULL DEFAULT '[]',
    created int NOT NULL DEFAULT 0, updated int NOT NULL DEFAULT 0, unchanged int NOT NULL DEFAULT 0, skipped int NOT NULL DEFAULT 0,
    loaded_by uuid NOT NULL, loaded_by_name varchar(160) NOT NULL, loaded_at timestamptz NOT NULL,
    undone_at timestamptz, undone_by uuid, undone_by_name varchar(160)
);
CREATE INDEX birth_import_batches_loaded_idx ON birth_import_batches (loaded_at DESC);
CREATE TABLE birth_import_batch_items (
    batch_id uuid NOT NULL REFERENCES birth_import_batches(id) ON DELETE CASCADE,
    checklist_id varchar(40) NOT NULL,
    action varchar(10) NOT NULL CHECK (action IN ('created','updated')),
    competence char(7) NOT NULL,
    previous jsonb,
    saved_updated_at timestamptz NOT NULL,
    PRIMARY KEY (batch_id, checklist_id),
    CONSTRAINT ck_birth_import_batch_items_previous CHECK ((action = 'created') = (previous IS NULL))
);
CREATE INDEX birth_import_batch_items_checklist_idx ON birth_import_batch_items (checklist_id);
CREATE TABLE birth_column_aliases (
    title_key varchar(300) PRIMARY KEY,
    target varchar(40) NOT NULL,
    title varchar(500) NOT NULL,
    taught_by uuid, taught_by_name varchar(160) NOT NULL, taught_at timestamptz NOT NULL
);
CREATE TABLE birth_month_deletions (
    id uuid PRIMARY KEY,
    competence char(7) NOT NULL,
    deleted_count int NOT NULL,
    records jsonb NOT NULL,
    deleted_by uuid NOT NULL, deleted_by_name varchar(160) NOT NULL, deleted_at timestamptz NOT NULL
);

-- Apagar mês: permissão nova por área, só do ADMIN (telas exclusivas de ADMIN "cirurgia-apagar-mes" e "parto-apagar-mes" no
-- ScreenCatalog, como "acessos"; telas exclusivas não têm linha em role/user_screen_access).
INSERT INTO permissions VALUES ('38e9aa53-de3e-5ac6-8065-af5d264a87c8', 'SURGERY_MONTH_DELETE', 'Acesso: SURGERY_MONTH_DELETE', true, 77);
INSERT INTO permissions VALUES ('3fddb34e-8bf8-52a5-91a8-4a84b08d47ac', 'BIRTH_MONTH_DELETE', 'Acesso: BIRTH_MONTH_DELETE', true, 78);
INSERT INTO role_permissions SELECT 'ADMIN', id FROM permissions WHERE name IN ('SURGERY_MONTH_DELETE', 'BIRTH_MONTH_DELETE');
