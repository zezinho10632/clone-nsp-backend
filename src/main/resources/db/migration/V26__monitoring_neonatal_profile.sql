-- 07/11/2026 — Douglas: perfil de perguntas das unidades neonatais (UTI NEONATAL, UCINCO, UCINCA; a regra de qual setor usa o perfil
-- está no domínio, MonitoringProfiles). A configuração das perguntas continua uma só, versionada: a nova versão (versão + 1) traz, ao lado
-- das perguntas padrão (`metas`, intocadas), o perfil `neonatal`, copiado do padrão da última versão gravada e ajustado:
--   Meta 02: só 8 perguntas yn, nesta ordem, todas no % (`apresentam` reaproveitada); as demais ficam desativadas (nunca apaga);
--   Meta 06: "Escala de MEWS …" vira "Escala de PEWS …" (mesmas chaves e respostas);
--   Meta 7.1 (id '71'): 6 perguntas yn só para noção (o domínio a mantém fora do Dashboard, da aprovação, do Boletim e do progresso).
-- Não mexe nas versões antigas nem nas respostas já lançadas. Idempotente: se a última versão já tem o perfil `neonatal`, nada muda.
-- A auditoria não tem autor de pessoa (usuário "Sistema"), como na V24.
DO $$
DECLARE
    latest monitoring_field_versions%ROWTYPE;
    base jsonb;
    new02 jsonb := '[
        {"key": "apresentam", "text": "Profissionais apresentam-se ao paciente / acompanhante?", "type": "yn", "percentage": true, "options": [], "active": true, "optional": false, "group": null, "when": null, "locked": false},
        {"key": "testes", "text": "*Testes (olhinho, coraçãozinho, linguinha, pezinho, orelhinha)", "type": "yn", "percentage": true, "options": [], "active": true, "optional": false, "group": null, "when": null, "locked": false},
        {"key": "amamentacao_ordenha", "text": "Amamentação / ordenha", "type": "yn", "percentage": true, "options": [], "active": true, "optional": false, "group": null, "when": null, "locked": false},
        {"key": "vacinas", "text": "Vacinas", "type": "yn", "percentage": true, "options": [], "active": true, "optional": false, "group": null, "when": null, "locked": false},
        {"key": "licencas_beneficios", "text": "Licenças / benefícios / certidão de nascimento", "type": "yn", "percentage": true, "options": [], "active": true, "optional": false, "group": null, "when": null, "locked": false},
        {"key": "cuidados_seguros_rn", "text": "Cuidados seguros com RN (banho / troca de fraldas / sinais de risco à vida do RN)", "type": "yn", "percentage": true, "options": [], "active": true, "optional": false, "group": null, "when": null, "locked": false},
        {"key": "uso_sog_sng", "text": "Em uso de SOG / SNG", "type": "yn", "percentage": true, "options": [], "active": true, "optional": false, "group": null, "when": null, "locked": false},
        {"key": "preparo_alta", "text": "Preparo para alta hospitalar", "type": "yn", "percentage": true, "options": [], "active": true, "optional": false, "group": null, "when": null, "locked": false}
    ]';
    new71 constant jsonb := '[
        {"key": "lesao_mamas", "text": "Presença de lesão em mamas", "type": "yn", "percentage": false, "options": [], "active": true, "optional": false, "group": null, "when": null, "locked": false},
        {"key": "mamas_turgidas", "text": "Mamas túrgidas", "type": "yn", "percentage": false, "options": [], "active": true, "optional": false, "group": null, "when": null, "locked": false},
        {"key": "edemas", "text": "Edemas", "type": "yn", "percentage": false, "options": [], "active": true, "optional": false, "group": null, "when": null, "locked": false},
        {"key": "fototerapia", "text": "RN em uso de fototerapia", "type": "yn", "percentage": false, "options": [], "active": true, "optional": false, "group": null, "when": null, "locked": false},
        {"key": "ferida_operatoria", "text": "Ferida operatória (se complicações)", "type": "yn", "percentage": false, "options": [], "active": true, "optional": false, "group": null, "when": null, "locked": false},
        {"key": "orientacao_amamentacao", "text": "Recebeu orientação referente à amamentação para mitigar prováveis lesões", "type": "yn", "percentage": false, "options": [], "active": true, "optional": false, "group": null, "when": null, "locked": false}
    ]';
    rest02 jsonb;
    new06 jsonb;
    neonatal jsonb;
    stamp timestamptz := now();
BEGIN
    SELECT * INTO latest FROM monitoring_field_versions ORDER BY version DESC LIMIT 1 FOR UPDATE;
    IF NOT FOUND THEN
        RAISE NOTICE 'Sem configuração de monitoramento gravada; nada a acrescentar';
        RETURN;
    END IF;
    IF jsonb_typeof(latest.payload->'neonatal') = 'object' AND latest.payload->'neonatal' <> '{}'::jsonb THEN
        RETURN;
    END IF;
    base := latest.payload->'metas';
    -- Meta 02: as 8 novas e, depois delas, o que já existia (desativado), sem repetir chave.
    SELECT coalesce(jsonb_agg(jsonb_set(e, '{active}', 'false'::jsonb) ORDER BY ord), '[]'::jsonb) INTO rest02
      FROM jsonb_array_elements(base->'02') WITH ORDINALITY t(e, ord)
     WHERE NOT EXISTS (SELECT 1 FROM jsonb_array_elements(new02) n WHERE n->>'key' = e->>'key');
    new02 := new02 || rest02;
    -- Meta 06: só os textos da escala mudam.
    SELECT coalesce(jsonb_agg(CASE e->>'key'
               WHEN 'mews_adm' THEN jsonb_set(e, '{text}', to_jsonb('Escala de PEWS na admissão'::text))
               WHEN 'mews_dia' THEN jsonb_set(e, '{text}', to_jsonb('Escala de PEWS diária'::text))
               ELSE e END ORDER BY ord), '[]'::jsonb) INTO new06
      FROM jsonb_array_elements(base->'06') WITH ORDINALITY t(e, ord);
    neonatal := ((base - '02') - '06') || jsonb_build_object('02', new02, '06', new06, '71', new71);
    INSERT INTO monitoring_field_versions(version, payload) VALUES (
        latest.version + 1,
        jsonb_set(jsonb_set(jsonb_set(jsonb_set(latest.payload, '{version}', to_jsonb(latest.version + 1)),
            '{neonatal}', neonatal),
            '{updatedBy}', 'null'::jsonb),
            '{updatedAt}', to_jsonb(to_char(stamp AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS.US"Z"'))));
    INSERT INTO audit_logs(id, user_id, user_email, user_name, action, resource, details, created_at)
    VALUES (gen_random_uuid(), '00000000-0000-0000-0000-000000000000', 'sistema', 'Sistema', 'UPDATE', 'MonitoringFields',
            'Neonatal: perfil de perguntas criado (Meta 02 com 8 perguntas, PEWS na Meta 06, Meta 7.1 nova)', stamp);
END
$$;
