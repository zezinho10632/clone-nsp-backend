CREATE TABLE surgery_checklists (
    id varchar(40) PRIMARY KEY,
    competence char(7) NOT NULL,
    origin varchar(10) NOT NULL CHECK (origin IN ('planilha','sistema')),
    sector varchar(2) CHECK (sector IN ('HH','CC')),
    unit varchar(40), procedure_date date, admission_date date, collection_date date,
    initials varchar(12), record varchar(12), answers jsonb NOT NULL, invalid_dates jsonb,
    sheet varchar(20), sheet_row int, created_by uuid, created_by_name varchar, updated_by_name varchar,
    created_at timestamptz, updated_at timestamptz
);
CREATE INDEX surgery_checklists_competence_idx ON surgery_checklists(competence);
CREATE INDEX surgery_checklists_created_by_idx ON surgery_checklists(created_by);
INSERT INTO permissions VALUES ('93d52093-c65e-5a71-bae8-857eb9b06ea1', 'SURGERY_CHECKLIST', 'Acesso: SURGERY_CHECKLIST', true, 73);
INSERT INTO permissions VALUES ('0573599e-302c-5f4b-9ca8-e0b5691de48b', 'SURGERY_CENTRAL_VIEW', 'Acesso: SURGERY_CENTRAL_VIEW', true, 74);
INSERT INTO role_permissions SELECT 'ADMIN', id FROM permissions WHERE name IN ('SURGERY_CHECKLIST','SURGERY_CENTRAL_VIEW');
INSERT INTO role_permissions SELECT 'MANAGER', id FROM permissions WHERE name IN ('SURGERY_CHECKLIST','SURGERY_CENTRAL_VIEW');
INSERT INTO role_permissions SELECT 'COLLABORATOR', id FROM permissions WHERE name = 'SURGERY_CHECKLIST';
ALTER TABLE role_screen_access DROP CONSTRAINT role_screen_access_screen_check;
ALTER TABLE role_screen_access ADD CONSTRAINT role_screen_access_screen_check CHECK (screen IN ('dashboard', 'serie-historica', 'cadastros', 'indicadores', 'notificacoes', 'changelog', 'carregar-planilha', 'auditoria', 'raio-x', 'usuarios', 'acessos', 'monitoramento-painel', 'central', 'campos-metas', 'distribuicao', 'meu-monitoramento', 'cirurgia-central', 'cirurgia-lancamentos'));
ALTER TABLE user_screen_access DROP CONSTRAINT user_screen_access_screen_check;
ALTER TABLE user_screen_access ADD CONSTRAINT user_screen_access_screen_check CHECK (screen IN ('dashboard', 'serie-historica', 'cadastros', 'indicadores', 'notificacoes', 'changelog', 'carregar-planilha', 'auditoria', 'raio-x', 'usuarios', 'acessos', 'monitoramento-painel', 'central', 'campos-metas', 'distribuicao', 'meu-monitoramento', 'cirurgia-central', 'cirurgia-lancamentos'));
INSERT INTO role_screen_access VALUES ('MANAGER','cirurgia-central',true), ('MANAGER','cirurgia-lancamentos',true),
    ('COLLABORATOR','cirurgia-central',false), ('COLLABORATOR','cirurgia-lancamentos',true);
ALTER TABLE audit_logs DROP CONSTRAINT audit_logs_action_check;
ALTER TABLE audit_logs ADD CONSTRAINT audit_logs_action_check CHECK (action IN (
    'CREATE','INSERT','UPDATE','MODIFY','DELETE','REMOVE','ADD_PERMISSION','REMOVE_PERMISSION','CLOSE','REOPEN',
    'BATCH_CREATE','INSERT_BATCH','UPSERT_BATCH','PASSWORD_CHANGE','PROFILE_IMAGE_UPDATE','LOG',
    'XRAY_RUN','XRAY_READING','XRAY_FINDING','XRAY_REPORT','SURGERY_CREATE','SURGERY_UPDATE'
));
