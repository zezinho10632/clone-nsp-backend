-- 09/11/2026 — Douglas, opção A (autorização igual à do Zezinho): ficam os 25 em andamento;
-- saem somente os 24 completos de CC/2026-09, se houver exatamente 49 = 24 + 25.
-- O import normaliza CENTRO CIRÚRGICO (sem acento/caixa) para CC; V11 restringe sector a HH/CC.
-- Mesma exclusão física da V22: answers/collaborators pertencem à linha, sem FKs para ela.
-- Nenhuma outra tabela é alterada; audit_logs continua imutável.
DO $$
DECLARE
    total integer;
    complete_ids varchar[];
    completed integer;
    removed integer;
BEGIN
    -- Mantém a contagem/classificação estáveis até a exclusão, inclusive contra novas inserções.
    LOCK TABLE surgery_checklists IN SHARE ROW EXCLUSIVE MODE;

    -- Retrato de SurgeryCatalog + SurgeryRules.momentState/isComplete usado por
    -- SurgeryStatisticsCalculator e pela Central (stats.complete e total - complete).
    -- Todos os 4 momentos têm perguntas incondicionais: não há momento aplicável vazio.
    -- Completo = todas as perguntas aplicáveis não nulas/não vazias, inclusive info e assinaturas.
    -- Não é conformidade: NÃO, NÃO SE APLICA e até espaço são preenchidos (sem trim).
    -- As 6 condicionais só se aplicam quando a resposta da chave mãe é exatamente SIM.
    WITH questions(key, parent) AS (VALUES
        ('nome', NULL),
        ('ignorado', NULL),
        ('termo_cir', NULL),
        ('termo_anest', NULL),
        ('sitio', NULL),
        ('procedimento', NULL),
        ('lateralidade', NULL),
        ('alergia', NULL),
        ('acesso', NULL),
        ('materiais', NULL),
        ('opme', NULL),
        ('atb_necessidade', NULL),
        ('equip_anest', NULL),
        ('monitorizacao', NULL),
        ('medicacoes', NULL),
        ('vad', NULL),
        ('vad_equip', 'vad'),
        ('perda_sangue', NULL),
        ('reserva_sangue', 'perda_sangue'),
        ('reserva_uti', NULL),
        ('leito', 'reserva_uti'),
        ('tev', NULL),
        ('hipotermia', NULL),
        ('aquecedor', 'hipotermia'),
        ('equipe', NULL),
        ('to_sitio', NULL),
        ('to_procedimento', NULL),
        ('atb_60', 'atb_necessidade'),
        ('esterilizacao', NULL),
        ('cont_compressas', NULL),
        ('cont_instrumentais', NULL),
        ('cont_perfuro', NULL),
        ('proc_realizado', NULL),
        ('so_compressas', NULL),
        ('so_instrumentais', NULL),
        ('so_perfuro', NULL),
        ('biopsia', NULL),
        ('biopsia_id', 'biopsia'),
        ('problema_equip', NULL),
        ('intercorrencia', NULL),
        ('cuidados_cir', NULL),
        ('cuidados_anest', NULL),
        ('ass_condutor', NULL),
        ('ass_anestesista', NULL),
        ('ass_cirurgiao', NULL),
        ('ass_enfermeira', NULL)
    ), classified AS (
        SELECT r.id, NOT EXISTS (
            SELECT 1 FROM questions q
            WHERE (q.parent IS NULL OR r.answers ->> q.parent = 'SIM')
              AND coalesce(r.answers ->> q.key, '') = ''
        ) AS complete
        FROM surgery_checklists r
        WHERE r.sector = 'CC' AND r.competence = '2026-09'
    )
    SELECT count(*), array_agg(id) FILTER (WHERE complete)
    INTO total, complete_ids FROM classified;
    completed := coalesce(cardinality(complete_ids), 0);

    IF total <> 49 OR completed <> 24 OR total - completed <> 25 THEN
        RAISE NOTICE 'Cirurgia Segura CC 2026-09: % checklists, % completos, % em andamento (esperado 49/24/25); nada foi excluído', total, completed, total - completed;
        RETURN;
    END IF;

    DELETE FROM surgery_checklists
    WHERE sector = 'CC' AND competence = '2026-09' AND id = ANY(complete_ids);
    GET DIAGNOSTICS removed = ROW_COUNT;
    RAISE NOTICE 'Cirurgia Segura CC 2026-09: % completos excluídos; restam % em andamento', removed, total - removed;
END
$$;
