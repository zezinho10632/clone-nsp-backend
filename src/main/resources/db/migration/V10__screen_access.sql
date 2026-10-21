-- Screen defaults derived from navigation.ts, route meta and V2/V8 role grants.
INSERT INTO permissions VALUES ('f841f898-a242-5840-96a2-6fc5549d6921', 'DASHBOARD_VIEW', 'Acesso: DASHBOARD_VIEW', true, 68);
INSERT INTO permissions VALUES ('a91c1dc5-a5c9-5baf-b3f6-358af5b670b3', 'HISTORICAL_SERIES_VIEW', 'Acesso: HISTORICAL_SERIES_VIEW', true, 69);
INSERT INTO permissions VALUES ('83ed678c-41c1-5b9d-87f3-770cd05e3223', 'SPREADSHEET_IMPORT', 'Acesso: SPREADSHEET_IMPORT', true, 70);
INSERT INTO permissions VALUES ('3c3626f4-6e8d-5ebc-9b9d-f2c17070d05e', 'MONITORING_CENTRAL_VIEW', 'Acesso: MONITORING_CENTRAL_VIEW', true, 71);
INSERT INTO permissions VALUES ('ea3819d0-5f4a-5c83-abcd-b136b4fbed4e', 'ACCESS_MANAGE', 'Acesso: ACCESS_MANAGE', true, 72);
INSERT INTO role_permissions SELECT 'ADMIN', id FROM permissions WHERE name IN ('DASHBOARD_VIEW', 'HISTORICAL_SERIES_VIEW', 'SPREADSHEET_IMPORT', 'MONITORING_CENTRAL_VIEW', 'ACCESS_MANAGE');
INSERT INTO role_permissions SELECT 'MANAGER', id FROM permissions WHERE name IN ('DASHBOARD_VIEW','HISTORICAL_SERIES_VIEW','SPREADSHEET_IMPORT','MONITORING_CENTRAL_VIEW');
CREATE TABLE role_screen_access (
    role varchar(20) NOT NULL CHECK (role IN ('MANAGER','COLLABORATOR')),
    screen varchar(60) NOT NULL CHECK (screen IN ('dashboard', 'serie-historica', 'cadastros', 'indicadores', 'notificacoes', 'changelog', 'carregar-planilha', 'auditoria', 'raio-x', 'usuarios', 'acessos', 'monitoramento-painel', 'central', 'campos-metas', 'distribuicao', 'meu-monitoramento')),
    allowed boolean NOT NULL,
    CHECK (screen NOT IN ('usuarios','acessos')),
    PRIMARY KEY (role, screen)
);
CREATE TABLE user_screen_access (
    user_id uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    screen varchar(60) NOT NULL CHECK (screen IN ('dashboard', 'serie-historica', 'cadastros', 'indicadores', 'notificacoes', 'changelog', 'carregar-planilha', 'auditoria', 'raio-x', 'usuarios', 'acessos', 'monitoramento-painel', 'central', 'campos-metas', 'distribuicao', 'meu-monitoramento')),
    allowed boolean NOT NULL,
    CHECK (screen NOT IN ('usuarios','acessos')),
    PRIMARY KEY (user_id, screen)
);
INSERT INTO role_screen_access VALUES ('MANAGER', 'dashboard', true);
INSERT INTO role_screen_access VALUES ('MANAGER', 'serie-historica', true);
INSERT INTO role_screen_access VALUES ('MANAGER', 'cadastros', true);
INSERT INTO role_screen_access VALUES ('MANAGER', 'indicadores', true);
INSERT INTO role_screen_access VALUES ('MANAGER', 'notificacoes', true);
INSERT INTO role_screen_access VALUES ('MANAGER', 'changelog', true);
INSERT INTO role_screen_access VALUES ('MANAGER', 'carregar-planilha', true);
INSERT INTO role_screen_access VALUES ('MANAGER', 'auditoria', false);
INSERT INTO role_screen_access VALUES ('MANAGER', 'raio-x', false);
INSERT INTO role_screen_access VALUES ('MANAGER', 'monitoramento-painel', true);
INSERT INTO role_screen_access VALUES ('MANAGER', 'central', true);
INSERT INTO role_screen_access VALUES ('MANAGER', 'campos-metas', true);
INSERT INTO role_screen_access VALUES ('MANAGER', 'distribuicao', false);
INSERT INTO role_screen_access VALUES ('MANAGER', 'meu-monitoramento', false);
INSERT INTO role_screen_access VALUES ('COLLABORATOR', 'dashboard', false);
INSERT INTO role_screen_access VALUES ('COLLABORATOR', 'serie-historica', false);
INSERT INTO role_screen_access VALUES ('COLLABORATOR', 'cadastros', false);
INSERT INTO role_screen_access VALUES ('COLLABORATOR', 'indicadores', false);
INSERT INTO role_screen_access VALUES ('COLLABORATOR', 'notificacoes', false);
INSERT INTO role_screen_access VALUES ('COLLABORATOR', 'changelog', false);
INSERT INTO role_screen_access VALUES ('COLLABORATOR', 'carregar-planilha', false);
INSERT INTO role_screen_access VALUES ('COLLABORATOR', 'auditoria', false);
INSERT INTO role_screen_access VALUES ('COLLABORATOR', 'raio-x', false);
INSERT INTO role_screen_access VALUES ('COLLABORATOR', 'monitoramento-painel', false);
INSERT INTO role_screen_access VALUES ('COLLABORATOR', 'central', false);
INSERT INTO role_screen_access VALUES ('COLLABORATOR', 'campos-metas', false);
INSERT INTO role_screen_access VALUES ('COLLABORATOR', 'distribuicao', false);
INSERT INTO role_screen_access VALUES ('COLLABORATOR', 'meu-monitoramento', true);
