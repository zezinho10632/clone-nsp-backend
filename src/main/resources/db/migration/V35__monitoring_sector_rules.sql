-- 22/11/2026 — Zezinho (pedido "regras configuráveis por unidade"; migration autorizada): as regras por unidade do monitoramento saem do
-- código e passam a ser linhas que o administrador muda na tela "Regras por unidade". Só tabela nova e a carga das regras que já valiam:
-- nenhum lançamento, resultado ou indicador é alterado.
--   rule       UNIT_TYPE (INTENSIVE_CARE | WARD) ou QUESTION_PROFILE (standard | neonatal)
--   valid_from primeira competência "AAAA-MM" em que o valor vale; nulo = desde sempre
--   changed_by nulo = gravada por esta migration
-- A regra em vigor num mês é a de maior valid_from até aquele mês (domínio: MonitoringSectorRules).
CREATE TABLE monitoring_sector_rules (
    id uuid PRIMARY KEY,
    sector_id uuid NOT NULL REFERENCES sectors(id) ON DELETE CASCADE,
    rule varchar(40) NOT NULL CHECK (rule IN ('UNIT_TYPE', 'QUESTION_PROFILE')),
    value varchar(40) NOT NULL,
    valid_from varchar(7) CHECK (valid_from ~ '^\d{4}-(0[1-9]|1[0-2])$'),
    changed_by uuid REFERENCES users(id),
    changed_by_name varchar(160) NOT NULL,
    changed_at timestamptz NOT NULL,
    CONSTRAINT ck_monitoring_sector_rules_value CHECK (
        (rule = 'UNIT_TYPE' AND value IN ('INTENSIVE_CARE', 'WARD')) OR (rule = 'QUESTION_PROFILE' AND value IN ('standard', 'neonatal')))
);
CREATE UNIQUE INDEX uq_monitoring_sector_rules ON monitoring_sector_rules (sector_id, rule, coalesce(valid_from, ''));

-- Carga das regras que o código aplicava até aqui, com a mesma leitura do nome (sem acento e em maiúsculas):
--   tipo: a palavra "UTI" no nome = UTI; todas as demais = enfermaria (assim nenhuma unidade existente fica "a conferir");
--   perguntas: UTI NEONATAL, UCINCO e UCINCA = neonatal desde sempre; 3A desde 2026-10 (Douglas, 09/11/2026); 3B desde 2026-11 (07/11/2026).
WITH named AS (
    SELECT id, upper(translate(name, 'áàâãäéèêëíìîïóòôõöúùûüçÁÀÂÃÄÉÈÊËÍÌÎÏÓÒÔÕÖÚÙÛÜÇ', 'aaaaaeeeeiiiiooooouuuucAAAAAEEEEIIIIOOOOOUUUUC')) AS plain FROM sectors
), keyed AS (
    SELECT id, plain, regexp_replace(plain, '\s+', '', 'g') AS key FROM named
)
INSERT INTO monitoring_sector_rules (id, sector_id, rule, value, valid_from, changed_by, changed_by_name, changed_at)
SELECT gen_random_uuid(), id, 'UNIT_TYPE', CASE WHEN 'UTI' = ANY (regexp_split_to_array(plain, '[^A-Z0-9]+')) THEN 'INTENSIVE_CARE' ELSE 'WARD' END, NULL::varchar, NULL::uuid, 'Sistema', now() FROM keyed
UNION ALL
SELECT gen_random_uuid(), id, 'QUESTION_PROFILE', 'neonatal', NULL, NULL, 'Sistema', now() FROM keyed WHERE key IN ('UTINEONATAL', 'UCINCO', 'UCINCA')
UNION ALL
SELECT gen_random_uuid(), id, 'QUESTION_PROFILE', 'neonatal', CASE key WHEN '3A' THEN '2026-10' ELSE '2026-11' END, NULL, 'Sistema', now() FROM keyed WHERE key IN ('3A', '3B');
