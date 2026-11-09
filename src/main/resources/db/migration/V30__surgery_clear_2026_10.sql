-- 09/11/2026 — Douglas (migration autorizada): zerar outubro/2026 da Cirurgia Segura para recarregar os dados.
-- Nomes sem acento/caixa HOSPITAL DO HOMEM e CENTRO CIRURGICO são normalizados pelos importadores para HH/CC;
-- V11 restringe sector a esses códigos. Não confundir com unit (unidade de origem do paciente).
-- Mesma contagem da Central: SurgeryFilter.matches usa competence, e SurgeryStatisticsCalculator conta todas
-- as linhas de cada sector, de ambas as origens, completas ou não. Não há exclusão lógica.
-- Exclusão física como V22/V29: answers/collaborators saem com a linha; nenhuma tabela tem FK para ela.
-- Outras competências, setores e tabelas intactos; audit_logs continua imutável.
DO $$
DECLARE
    target record;
    total integer;
    removed integer;
BEGIN
    -- Mantém cada contagem estável até excluir, inclusive contra novas inserções (como V29).
    LOCK TABLE surgery_checklists IN SHARE ROW EXCLUSIVE MODE;

    FOR target IN SELECT * FROM (VALUES ('HH', 33), ('CC', 35)) AS targets(sector, expected)
    LOOP
        SELECT count(*) INTO total FROM surgery_checklists
        WHERE sector = target.sector AND competence = '2026-10';
        IF total <> target.expected THEN
            RAISE NOTICE 'Cirurgia Segura % 2026-10: % checklists (esperado %); nada foi excluído neste setor', target.sector, total, target.expected;
            CONTINUE;
        END IF;

        DELETE FROM surgery_checklists WHERE sector = target.sector AND competence = '2026-10';
        GET DIAGNOSTICS removed = ROW_COUNT;
        RAISE NOTICE 'Cirurgia Segura % 2026-10: % checklists excluídos', target.sector, removed;
    END LOOP;
END
$$;
