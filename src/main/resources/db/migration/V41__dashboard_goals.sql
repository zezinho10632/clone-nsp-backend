-- 01/12/2026 — melhorias para o Douglas (Q1, metas configuráveis; migration autorizada): as metas dos indicadores do Dashboard saem do
-- código (constantes no front) e viram linhas que o administrador muda na tela "Metas do Dashboard". Só estrutura e a carga dos
-- valores que já valiam: nenhum lançamento, resultado ou indicador é alterado, e nenhum número do Dashboard muda até alguém mudar uma meta.
--   indicator   chave do indicador de conformidade (as mesmas do Dashboard)
--   goal        meta em % inteiros (0 a 100)
--   valid_from  primeira competência "AAAA-MM" em que a meta vale; nulo = desde sempre
--   changed_by  nulo = gravada por esta migration
-- A meta em vigor num mês é a de maior valid_from até aquele mês (domínio: DashboardGoals).
CREATE TABLE dashboard_goals (
    id uuid PRIMARY KEY,
    indicator varchar(60) NOT NULL CHECK (indicator IN (
        'completeWristband', 'patientCommunication', 'medicationIdentified', 'handHygieneAdherence',
        'fallRiskAssessmentAdmission', 'fallRiskAssessment', 'pressureInjuryRiskAssessmentAdmission', 'pressureInjuryRiskAssessment')),
    goal smallint NOT NULL CHECK (goal BETWEEN 0 AND 100),
    valid_from varchar(7) CHECK (valid_from ~ '^\d{4}-(0[1-9]|1[0-2])$'),
    changed_by uuid REFERENCES users(id) ON DELETE SET NULL,
    changed_by_name varchar(160) NOT NULL,
    changed_at timestamptz NOT NULL
);
CREATE UNIQUE INDEX uq_dashboard_goals ON dashboard_goals (indicator, coalesce(valid_from, ''));

-- Metas de hoje (reunião de 26/10/2026: identificação, medicação e higiene das mãos em 90%), desde sempre.
INSERT INTO dashboard_goals (id, indicator, goal, valid_from, changed_by, changed_by_name, changed_at) VALUES
    ('7b0f0c1e-41a1-5a51-9a10-000000000001', 'completeWristband', 90, NULL, NULL, 'Sistema', now()),
    ('7b0f0c1e-41a1-5a51-9a10-000000000002', 'patientCommunication', 80, NULL, NULL, 'Sistema', now()),
    ('7b0f0c1e-41a1-5a51-9a10-000000000003', 'medicationIdentified', 90, NULL, NULL, 'Sistema', now()),
    ('7b0f0c1e-41a1-5a51-9a10-000000000004', 'handHygieneAdherence', 90, NULL, NULL, 'Sistema', now()),
    ('7b0f0c1e-41a1-5a51-9a10-000000000005', 'fallRiskAssessmentAdmission', 95, NULL, NULL, 'Sistema', now()),
    ('7b0f0c1e-41a1-5a51-9a10-000000000006', 'fallRiskAssessment', 80, NULL, NULL, 'Sistema', now()),
    ('7b0f0c1e-41a1-5a51-9a10-000000000007', 'pressureInjuryRiskAssessmentAdmission', 95, NULL, NULL, 'Sistema', now()),
    ('7b0f0c1e-41a1-5a51-9a10-000000000008', 'pressureInjuryRiskAssessment', 80, NULL, NULL, 'Sistema', now());

-- Tela "Metas do Dashboard": só o administrador (tela exclusiva de ADMIN `metas-dashboard` no ScreenCatalog, como "acessos").
INSERT INTO permissions VALUES ('1c5d6c8e-6f0b-5b6e-8a41-5d0f0c1e4141', 'DASHBOARD_GOALS_MANAGE', 'Acesso: DASHBOARD_GOALS_MANAGE', true, 80);
INSERT INTO role_permissions SELECT 'ADMIN', id FROM permissions WHERE name = 'DASHBOARD_GOALS_MANAGE';
