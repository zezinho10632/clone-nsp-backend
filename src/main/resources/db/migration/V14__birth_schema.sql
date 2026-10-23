CREATE TABLE birth_checklists (
    id varchar(40) PRIMARY KEY,
    competence char(7) NOT NULL,
    origin varchar(10) NOT NULL CHECK (origin IN ('planilha','sistema')),
    birth_date date, collection_date date, submitted_at varchar(19),
    initials varchar(12), record varchar(12),
    answers jsonb NOT NULL, details jsonb NOT NULL DEFAULT '{}', multi jsonb NOT NULL DEFAULT '{}',
    blood_loss_ml numeric(7,1), blood_loss_ic numeric(4,1),
    responsible varchar(80), sheet_row int,
    created_by uuid, created_by_name varchar, updated_by_name varchar,
    created_at timestamptz, updated_at timestamptz
);
CREATE INDEX birth_checklists_competence_idx ON birth_checklists(competence);
CREATE INDEX birth_checklists_created_by_idx ON birth_checklists(created_by);
INSERT INTO permissions VALUES ('c3589baf-9472-5e42-9fc3-67696635a785', 'BIRTH_CHECKLIST', 'Acesso: BIRTH_CHECKLIST', true, 75);
INSERT INTO permissions VALUES ('c40ecd17-4d57-58d4-a847-3bdf409f4682', 'BIRTH_CENTRAL_VIEW', 'Acesso: BIRTH_CENTRAL_VIEW', true, 76);
INSERT INTO role_permissions SELECT 'ADMIN', id FROM permissions WHERE name IN ('BIRTH_CHECKLIST','BIRTH_CENTRAL_VIEW');
INSERT INTO role_permissions SELECT 'MANAGER', id FROM permissions WHERE name IN ('BIRTH_CHECKLIST','BIRTH_CENTRAL_VIEW');
INSERT INTO role_permissions SELECT 'COLLABORATOR', id FROM permissions WHERE name = 'BIRTH_CHECKLIST';
ALTER TABLE role_screen_access DROP CONSTRAINT role_screen_access_screen_check;
ALTER TABLE role_screen_access ADD CONSTRAINT role_screen_access_screen_check CHECK (screen IN ('dashboard', 'serie-historica', 'cadastros', 'indicadores', 'notificacoes', 'changelog', 'carregar-planilha', 'auditoria', 'raio-x', 'usuarios', 'acessos', 'monitoramento-painel', 'campos-metas', 'distribuicao', 'meu-monitoramento', 'cirurgia-central', 'cirurgia-lancamentos', 'parto-central', 'parto-lancamentos'));
ALTER TABLE user_screen_access DROP CONSTRAINT user_screen_access_screen_check;
ALTER TABLE user_screen_access ADD CONSTRAINT user_screen_access_screen_check CHECK (screen IN ('dashboard', 'serie-historica', 'cadastros', 'indicadores', 'notificacoes', 'changelog', 'carregar-planilha', 'auditoria', 'raio-x', 'usuarios', 'acessos', 'monitoramento-painel', 'campos-metas', 'distribuicao', 'meu-monitoramento', 'cirurgia-central', 'cirurgia-lancamentos', 'parto-central', 'parto-lancamentos'));
INSERT INTO role_screen_access VALUES ('MANAGER','parto-central',true), ('MANAGER','parto-lancamentos',true),
    ('COLLABORATOR','parto-central',false), ('COLLABORATOR','parto-lancamentos',true);
ALTER TABLE audit_logs DROP CONSTRAINT audit_logs_action_check;
ALTER TABLE audit_logs ADD CONSTRAINT audit_logs_action_check CHECK (action IN (
    'CREATE','INSERT','UPDATE','MODIFY','DELETE','REMOVE','ADD_PERMISSION','REMOVE_PERMISSION','CLOSE','REOPEN',
    'BATCH_CREATE','INSERT_BATCH','UPSERT_BATCH','PASSWORD_CHANGE','PROFILE_IMAGE_UPDATE','LOG',
    'XRAY_RUN','XRAY_READING','XRAY_FINDING','XRAY_REPORT','SURGERY_CREATE','SURGERY_UPDATE','MONITORING_EXPORT','BIRTH_CREATE','BIRTH_UPDATE'
));
