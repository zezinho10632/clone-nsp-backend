ALTER TABLE surgery_checklists ALTER COLUMN sheet TYPE varchar(255);
ALTER TABLE surgery_checklists ADD COLUMN collaborators jsonb NOT NULL DEFAULT '{}';
