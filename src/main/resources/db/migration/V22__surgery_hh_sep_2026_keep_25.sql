-- 03/11/2026 — Douglas (ok explícito): Hospital do Homem (HH) tem 46 checklists da Cirurgia Segura em 2026-09;
-- ficam 25 e 21 são excluídos, escolhidos de forma reprodutível (primeiros 21 por md5(id)).
-- Só age se a contagem for exatamente 46; senão avisa e segue sem apagar nada.
-- Respostas (answers) e assinaturas/colaboradores (collaborators, V21) são colunas da própria linha e saem com ela;
-- nenhuma tabela tem FK para surgery_checklists e a tela não usa exclusão lógica (não há coluna deleted).
-- audit_logs é imutável (trigger append-only) e não guarda referência ao id do checklist: fica como está.
DO $$
DECLARE
    total integer;
    removed integer;
BEGIN
    SELECT count(*) INTO total FROM surgery_checklists WHERE sector = 'HH' AND competence = '2026-09';
    IF total <> 46 THEN
        RAISE NOTICE 'Cirurgia Segura HH 2026-09: % checklists (esperado 46); nada foi excluído', total;
        RETURN;
    END IF;
    DELETE FROM surgery_checklists
    WHERE id IN (
        SELECT id FROM surgery_checklists
        WHERE sector = 'HH' AND competence = '2026-09'
        ORDER BY md5(id::text), id
        LIMIT 21
    );
    GET DIAGNOSTICS removed = ROW_COUNT;
    RAISE NOTICE 'Cirurgia Segura HH 2026-09: % checklists excluídos; restam %', removed, total - removed;
END
$$;
