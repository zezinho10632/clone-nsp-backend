-- 05/11/2026 — Douglas (opção A): Meta 01 ganha "Placa de identificação correta" (yn, entra no %, ativa, não travada),
-- logo após `pulseira_alergia`. Acrescenta a pergunta à última versão da configuração gravada, como nova versão
-- (versão + 1), sem mexer nas versões antigas nem nas respostas já lançadas. Idempotente: se a chave já existe, nada muda.
-- A entrada de auditoria não tem autor de pessoa (usuário "Sistema"); a versão nova também fica sem `updatedBy`.
DO $$
DECLARE
    latest monitoring_field_versions%ROWTYPE;
    old01 jsonb;
    new01 jsonb := '[]'::jsonb;
    item jsonb;
    added boolean := false;
    question constant jsonb := '{"key": "placa_identificacao", "text": "Placa de identificação correta", "type": "yn", "percentage": true, "options": [], "active": true, "optional": false, "group": null, "when": null, "locked": false}';
    stamp timestamptz := now();
BEGIN
    SELECT * INTO latest FROM monitoring_field_versions ORDER BY version DESC LIMIT 1 FOR UPDATE;
    IF NOT FOUND THEN
        RAISE NOTICE 'Sem configuração de monitoramento gravada; nada a acrescentar';
        RETURN;
    END IF;
    old01 := latest.payload->'metas'->'01';
    IF old01 IS NULL OR EXISTS (SELECT 1 FROM jsonb_array_elements(old01) e WHERE e->>'key' = 'placa_identificacao') THEN
        RETURN;
    END IF;
    FOR item IN SELECT e FROM jsonb_array_elements(old01) WITH ORDINALITY t(e, ord) ORDER BY ord LOOP
        new01 := new01 || jsonb_build_array(item);
        IF item->>'key' = 'pulseira_alergia' THEN
            new01 := new01 || jsonb_build_array(question);
            added := true;
        END IF;
    END LOOP;
    IF NOT added THEN
        -- Sem `pulseira_alergia` na configuração gravada: vai antes das perguntas que não entram no percentual (tipo, observação).
        new01 := '[]'::jsonb;
        FOR item IN SELECT e FROM jsonb_array_elements(old01) WITH ORDINALITY t(e, ord) ORDER BY ord LOOP
            IF NOT added AND (item->>'percentage')::boolean IS NOT TRUE THEN
                new01 := new01 || jsonb_build_array(question);
                added := true;
            END IF;
            new01 := new01 || jsonb_build_array(item);
        END LOOP;
        IF NOT added THEN new01 := new01 || jsonb_build_array(question); END IF;
    END IF;
    INSERT INTO monitoring_field_versions(version, payload) VALUES (
        latest.version + 1,
        jsonb_set(jsonb_set(jsonb_set(jsonb_set(latest.payload, '{version}', to_jsonb(latest.version + 1)),
            '{metas,01}', new01),
            '{updatedBy}', 'null'::jsonb),
            '{updatedAt}', to_jsonb(to_char(stamp AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS.US"Z"'))));
    INSERT INTO audit_logs(id, user_id, user_email, user_name, action, resource, details, created_at)
    VALUES (gen_random_uuid(), '00000000-0000-0000-0000-000000000000', 'sistema', 'Sistema', 'UPDATE', 'MonitoringFields',
            'M01: nova pergunta "Placa de identificação correta"', stamp);
END
$$;
