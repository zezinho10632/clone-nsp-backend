-- Dados inteiramente fictícios para testar a V20.
INSERT INTO sectors(id,name,created_at,updated_at) VALUES ('00000000-0000-0000-0000-000000000021','Unidade Fictícia',now(),now());
INSERT INTO periods(id,sector_id,month,year,created_at,updated_at) VALUES ('00000000-0000-0000-0000-000000000022','00000000-0000-0000-0000-000000000021',11,2026,now(),now());
INSERT INTO monitoring_entries VALUES
('00000000-0000-0000-0000-000000000023','00000000-0000-0000-0000-000000000022','{"data":{"kind":"patient","name":"Ágata de Çedro Élios"},"deleted":true,"createdBy":{"name":"Autora Fictícia"},"updatedBy":{"name":"Gestora Fictícia"}}'),
('00000000-0000-0000-0000-000000000024','00000000-0000-0000-0000-000000000022','{"data":{"kind":"hygiene","professional":"ENFERMEIRO"},"createdBy":{"name":"Autor Fictício"}}');
INSERT INTO monitoring_fixes VALUES
('00000000-0000-0000-0000-000000000025','00000000-0000-0000-0000-000000000023','00000000-0000-0000-0000-000000000022','{"patient":"Dália e Bruma","field":"name","before":"Ágata de Çedro Élios","after":"Dália e Bruma","userName":"Gestora Fictícia"}'),
('00000000-0000-0000-0000-000000000026','00000000-0000-0000-0000-000000000024','00000000-0000-0000-0000-000000000022','{"patient":"Observação · ENFERMEIRO","field":"professional","before":"ENFERMEIRO","after":"MÉDICO","userName":"Gestora Fictícia"}');
INSERT INTO surgery_checklists(id,competence,origin,initials,answers,created_by_name,updated_by_name) VALUES ('FICTICIO-S','2026-11','sistema','Dália Bruma','{"nome":"SIM"}','Autora Fictícia','Gestora Fictícia');
INSERT INTO birth_checklists(id,competence,origin,initials,answers,responsible,created_by_name,updated_by_name) VALUES ('FICTICIO-B','2026-11','sistema','M.R.','{"nome_ig":"SIM"}','Responsável Fictícia','Autora Fictícia','Gestora Fictícia');
INSERT INTO audit_logs(id,user_id,user_email,user_name,action,resource,details,created_at) VALUES ('00000000-0000-0000-0000-000000000027','00000000-0000-0000-0000-000000000028','autor@example.test','Autora Fictícia','UPDATE','MonitoringEntry','Alterou lançamento de monitoramento 00000000-0000-0000-0000-000000000023',now());
