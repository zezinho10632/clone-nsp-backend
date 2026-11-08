-- 08/11/2026 — Douglas (opção "A"): zerar o Parto Seguro de 2026-10 para ele recarregar a planilha.
-- Apaga TODOS os checklists da competência (os da planilha e os lançados na tela).
-- Só age se a contagem for exatamente 25 (o que o Douglas vê na tela); senão avisa e segue sem apagar nada.
-- Outras competências não são tocadas. Respostas, detalhes e perda sanguínea são colunas da própria linha e saem com ela;
-- nenhuma tabela tem FK para birth_checklists e a tela não usa exclusão lógica (não há coluna deleted).
-- audit_logs é imutável (trigger append-only) e não guarda referência ao id do checklist: fica como está.
DO $$
DECLARE
    total integer;
    removed integer;
BEGIN
    SELECT count(*) INTO total FROM birth_checklists WHERE competence = '2026-10';
    IF total <> 25 THEN
        RAISE NOTICE 'Parto Seguro 2026-10: % checklists (esperado 25); nada foi excluído', total;
        RETURN;
    END IF;
    DELETE FROM birth_checklists WHERE competence = '2026-10';
    GET DIAGNOSTICS removed = ROW_COUNT;
    RAISE NOTICE 'Parto Seguro 2026-10: % checklists excluídos', removed;
END
$$;
