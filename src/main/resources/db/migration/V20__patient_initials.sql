-- LGPD, 03/11/2026. Altera exclusivamente:
-- monitoring_entries.payload.data.name (kind=patient, inclusive excluídos);
-- monitoring_fixes.payload.patient (exceto observações de higiene),
-- monitoring_fixes.payload.before/after quando field=name;
-- surgery_checklists.initials; birth_checklists.initials.
-- Autoria, responsáveis, perguntas/respostas de conferência e audit_logs são preservados.
CREATE OR REPLACE FUNCTION patient_initials(value text) RETURNS text
LANGUAGE sql IMMUTABLE STRICT PARALLEL SAFE AS $$
    WITH parts AS (
        SELECT (m)[1] AS word, ord
        FROM regexp_matches(regexp_replace(normalize(value, NFD), U&'[\0300-\036f]+', '', 'g'), '[A-Za-z]+', 'g') WITH ORDINALITY AS r(m, ord)
    )
    SELECT CASE WHEN count(*) = 1 AND bool_and(word = upper(word))
                THEN max(word)
                WHEN count(*) > 1 AND bool_and(length(word) = 1) AND position('.' in value) > 0
                THEN string_agg(upper(word), '' ORDER BY ord)
                ELSE coalesce(string_agg(left(upper(word), 1), '' ORDER BY ord)
                    FILTER (WHERE upper(word) NOT IN ('DE','DA','DO','DAS','DOS','E')), '') END
    FROM parts;
$$;

UPDATE monitoring_entries
SET payload = jsonb_set(payload, '{data,name}', to_jsonb(patient_initials(payload #>> '{data,name}')))
WHERE payload #>> '{data,kind}' = 'patient'
  AND payload #>> '{data,name}' IS DISTINCT FROM patient_initials(payload #>> '{data,name}');

UPDATE monitoring_fixes
SET payload = jsonb_set(payload, '{patient}', to_jsonb(patient_initials(payload->>'patient')))
WHERE EXISTS (SELECT 1 FROM monitoring_entries e WHERE e.id = monitoring_fixes.entry_id AND e.payload #>> '{data,kind}' = 'patient')
  AND payload->>'patient' IS DISTINCT FROM patient_initials(payload->>'patient');

UPDATE monitoring_fixes
SET payload = jsonb_set(payload, '{before}', to_jsonb(patient_initials(payload->>'before')))
WHERE payload->>'field' = 'name'
  AND payload->>'before' IS DISTINCT FROM patient_initials(payload->>'before');
UPDATE monitoring_fixes
SET payload = jsonb_set(payload, '{after}', to_jsonb(patient_initials(payload->>'after')))
WHERE payload->>'field' = 'name'
  AND payload->>'after' IS DISTINCT FROM patient_initials(payload->>'after');

UPDATE surgery_checklists SET initials = patient_initials(initials)
WHERE initials IS DISTINCT FROM patient_initials(initials);
UPDATE birth_checklists SET initials = patient_initials(initials)
WHERE initials IS DISTINCT FROM patient_initials(initials);
