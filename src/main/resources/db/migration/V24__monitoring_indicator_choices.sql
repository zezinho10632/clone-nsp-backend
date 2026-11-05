-- Pergunta escolhida pela unidade para representar a Meta 01, 02, 03, 05, 06 ou 07 no Dashboard, por competência. Só tabela nova.
CREATE TABLE monitoring_indicator_choices (
    period_id uuid NOT NULL REFERENCES periods(id) ON DELETE CASCADE,
    meta varchar(2) NOT NULL CHECK (meta IN ('01', '02', '03', '05', '06', '07')),
    question_key varchar(80) NOT NULL,
    chosen_by uuid NOT NULL REFERENCES users(id),
    chosen_by_name varchar(160) NOT NULL,
    chosen_at timestamptz NOT NULL,
    PRIMARY KEY (period_id, meta)
);
