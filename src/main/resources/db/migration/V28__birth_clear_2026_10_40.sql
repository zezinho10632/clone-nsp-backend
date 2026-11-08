-- 08/11/2026 — Douglas, segunda tentativa: a Central mostra 40 checklists do Parto Seguro em 2026-10 e a V27 (trava 25) não apagou nada.
-- Apaga TODOS os checklists da competência (os da planilha e os lançados na tela).
-- Só age se a contagem for exatamente 40; senão avisa e segue sem apagar nada.
-- Outras competências e tabelas não são tocadas (mesmas garantias da V27: sem FK para birth_checklists, audit_logs imutável).
DO $$
DECLARE
    total integer;
    removed integer;
BEGIN
    SELECT count(*) INTO total FROM birth_checklists WHERE competence = '2026-10';
    IF total <> 40 THEN
        RAISE NOTICE 'Parto Seguro 2026-10: % checklists (esperado 40); nada foi excluído', total;
        RETURN;
    END IF;
    DELETE FROM birth_checklists WHERE competence = '2026-10';
    GET DIAGNOSTICS removed = ROW_COUNT;
    RAISE NOTICE 'Parto Seguro 2026-10: % checklists excluídos', removed;
END
$$;
