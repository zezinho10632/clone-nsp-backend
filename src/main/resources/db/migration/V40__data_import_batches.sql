-- 01/12/2026 — pacote "dados" (migration autorizada pelo dono): desfazer carga da planilha mensal e da lista de notificações do ano.
-- Só estrutura nova; nenhuma linha existente é alterada ou apagada.
--   data_import_batches: uma carga gravada (nunca o ensaio): arquivo, tipo (MONTHLY | NOTIFICATION_LIST), ano, contagens por mês, quem e quando,
--     e quem desfez e quando.
--   data_import_batch_items: uma linha por registro que a carga criou, alterou ou apagou nas tabelas de indicadores e de notificações
--     (compliance_indicators, fall_risk_assessments, pressure_injury_risk_assessments, notification_totals, self_notifications,
--     notifications_by_classification, notifications_by_professional_category, notifications_by_description, adverse_events).
--     `previous` = a linha inteira antes da carga (to_jsonb), só nas alteradas e nas apagadas; `saved_updated_at` = updated_at depois da carga
--     (criadas e alteradas): se mudou depois, o desfazer deixa como está.
-- LGPD: guardam a mesma linha que já está nas tabelas de origem (números por unidade e mês; nada de paciente); não vão para a auditoria,
-- que registra só contagens, nome do arquivo e id do lote.
CREATE TABLE data_import_batches (
    id uuid PRIMARY KEY,
    kind varchar(20) NOT NULL CHECK (kind IN ('MONTHLY', 'NOTIFICATION_LIST')),
    file_name varchar(255) NOT NULL,
    year int NOT NULL CHECK (year BETWEEN 2000 AND 2100),
    months jsonb NOT NULL DEFAULT '[]',                       -- [{month, created, updated, deleted}]
    created int NOT NULL DEFAULT 0, updated int NOT NULL DEFAULT 0, deleted int NOT NULL DEFAULT 0,
    loaded_by uuid NOT NULL, loaded_by_name varchar(160) NOT NULL, loaded_at timestamptz NOT NULL,
    undone_at timestamptz, undone_by uuid, undone_by_name varchar(160)
);
CREATE INDEX data_import_batches_loaded_idx ON data_import_batches (loaded_at DESC);

-- Sem FK para as tabelas de origem: o registro ou o período pode sumir depois (apagar setor) e o desfazer conta como "já não existe".
CREATE TABLE data_import_batch_items (
    batch_id uuid NOT NULL REFERENCES data_import_batches(id) ON DELETE CASCADE,
    table_name varchar(60) NOT NULL,
    row_id uuid NOT NULL,
    period_id uuid NOT NULL,
    action varchar(10) NOT NULL CHECK (action IN ('created', 'updated', 'deleted')),
    previous jsonb,
    saved_updated_at timestamptz,
    PRIMARY KEY (batch_id, table_name, row_id),
    CONSTRAINT ck_data_import_items_previous CHECK ((action = 'created') = (previous IS NULL)),
    CONSTRAINT ck_data_import_items_saved CHECK ((action = 'deleted') = (saved_updated_at IS NULL))
);
