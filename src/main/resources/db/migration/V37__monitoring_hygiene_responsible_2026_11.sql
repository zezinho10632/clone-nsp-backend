-- Atribuição excepcional da Meta 05 em novembro; sem alterar envio, aprovação ou indicadores.
DO $$
DECLARE
    target_user constant uuid := 'c09f5361-81b9-474f-879f-ea3bb2a0936a';
    previous_user constant uuid := '80d2819c-773d-482f-b77c-82a9336bda6c';
    transfer_sector constant uuid := '83996e55-4bfc-5b52-a63b-b89809afd8b3';
    targets uuid[] := ARRAY[transfer_sector, '1f33bc3b-6eab-5713-a83a-3596b3fa36a2'::uuid];
    matches uuid[];
    sector uuid;
    unit monitoring_distributions%ROWTYPE;
    person jsonb;
    candidates uuid[];
    stamp timestamptz := now();
BEGIN
    SELECT jsonb_build_object('id', id, 'name', name, 'email', email) INTO person FROM users WHERE id = target_user;
    IF person IS NULL THEN
        RAISE NOTICE 'Usuário da Meta 05 ausente (%); atribuição e transferência puladas', target_user;
        RETURN;
    END IF;
    SELECT array_agg(id) INTO matches FROM sectors
    WHERE regexp_replace(translate(upper(name), 'ÁÀÂÃÄÉÈÊËÍÌÎÏÓÒÔÕÖÚÙÛÜÇ', 'AAAAAEEEEIIIIOOOOOUUUUC'), '[[:space:]]', '', 'g') = '2C';
    IF coalesce(cardinality(matches), 0) = 1 THEN
        targets := targets || matches;
    ELSE
        RAISE NOTICE 'Setor 2C ausente ou ambíguo (% correspondências); só ele foi pulado', coalesce(cardinality(matches), 0);
    END IF;
    FOREACH sector IN ARRAY targets LOOP
        SELECT d.* INTO unit FROM monitoring_distributions d JOIN periods p ON p.id = d.period_id
        WHERE p.sector_id = sector AND p.year = 2026 AND p.month = 11 AND d.payload->>'competence' = '2026-11'
        FOR UPDATE OF d;
        IF NOT FOUND THEN
            RAISE NOTICE 'Distribuição de 2026-11 ausente para %; unidade pulada', sector;
            CONTINUE;
        END IF;
        IF unit.payload->'hygieneResponsible' IS DISTINCT FROM person THEN
            UPDATE monitoring_distributions SET payload = jsonb_set(payload, '{hygieneResponsible}', person) WHERE period_id = unit.period_id;
            INSERT INTO audit_logs(id, user_id, user_email, user_name, action, resource, details, period_month, period_year, created_at)
            VALUES (gen_random_uuid(), '00000000-0000-0000-0000-000000000000', 'sistema', 'Sistema', 'UPDATE', 'MonitoringDistribution',
                format('Responsável da Meta 05: %s; unidade %s; competência 2026-11 (V37)', target_user, sector), 11, 2026, stamp);
        END IF;
    END LOOP;

    -- Trava as linhas antes da contagem: apenas observações ativas do autor e mês pedidos.
    SELECT array_agg(id) INTO candidates FROM (
        SELECT e.id FROM monitoring_entries e JOIN periods p ON p.id = e.period_id
        WHERE p.sector_id = transfer_sector AND p.year = 2026 AND p.month = 11
          AND e.payload #>> '{data,competence}' = '2026-11'
          AND e.payload #>> '{data,sectorId}' = transfer_sector::text
          AND e.payload #>> '{data,kind}' = 'hygiene'
          AND coalesce((e.payload->>'deleted')::boolean, false) = false
          AND e.payload #>> '{createdBy,id}' = previous_user::text
        FOR UPDATE OF e
    ) locked;
    IF coalesce(cardinality(candidates), 0) <> 10 THEN
        RAISE NOTICE 'Transferência Meta 05 não realizada: esperadas 10 observações, encontradas % (V37)', coalesce(cardinality(candidates), 0);
    ELSE
        -- Autoria usada pela tela e último lançamento; o histórico anterior permanece imutável.
        UPDATE monitoring_entries SET payload = jsonb_set(jsonb_set(payload, '{createdBy}', person), '{updatedBy}',
            CASE WHEN payload #>> '{updatedBy,id}' = previous_user::text THEN person ELSE payload->'updatedBy' END)
        WHERE id = ANY(candidates);
        INSERT INTO audit_logs(id, user_id, user_email, user_name, action, resource, details, period_month, period_year, created_at)
        VALUES (gen_random_uuid(), '00000000-0000-0000-0000-000000000000', 'sistema', 'Sistema', 'UPDATE', 'MonitoringEntry',
            format('Transferiu autoria de 10 observações Meta 05 de %s para %s; unidade %s; competência 2026-11 (V37)', previous_user, target_user, transfer_sector), 11, 2026, stamp);
    END IF;
END
$$;
