-- Somente leitura; pode rodar antes ou depois da V20. Não exibe nomes.
-- Mede conversão bruta: após V20 também conta iniciais concatenadas que encurtariam.
-- Não use para decidir reaplicar V20: Flyway executa a conversão uma única vez.
WITH campos(campo) AS (VALUES
    ('monitoring_entries.payload.data.name'),
    ('monitoring_fixes.payload.patient'),
    ('monitoring_fixes.payload.before'),
    ('monitoring_fixes.payload.after'),
    ('surgery_checklists.initials'),
    ('birth_checklists.initials')
), nomes AS (
SELECT 'monitoring_entries.payload.data.name' AS campo, payload #>> '{data,name}' AS value FROM monitoring_entries WHERE payload #>> '{data,kind}' = 'patient'
UNION ALL
SELECT 'monitoring_fixes.payload.patient' AS campo, payload->>'patient' AS value FROM monitoring_fixes WHERE EXISTS (SELECT 1 FROM monitoring_entries e WHERE e.id = monitoring_fixes.entry_id AND e.payload #>> '{data,kind}' = 'patient')
UNION ALL
SELECT 'monitoring_fixes.payload.before' AS campo, payload->>'before' AS value FROM monitoring_fixes WHERE payload->>'field' = 'name'
UNION ALL
SELECT 'monitoring_fixes.payload.after' AS campo, payload->>'after' AS value FROM monitoring_fixes WHERE payload->>'field' = 'name'
UNION ALL
SELECT 'surgery_checklists.initials' AS campo, initials AS value FROM surgery_checklists WHERE true
UNION ALL
SELECT 'birth_checklists.initials' AS campo, initials AS value FROM birth_checklists WHERE true
), contagem AS (
 SELECT campo, count(*) FILTER (WHERE value IS NOT NULL AND value IS DISTINCT FROM converted) AS registros
 FROM nomes CROSS JOIN LATERAL (
    WITH parts AS (
        SELECT (m)[1] AS word, ord
        FROM regexp_matches(regexp_replace(normalize(value, NFD), U&'[\0300-\036f]+', '', 'g'), '[A-Za-z]+', 'g') WITH ORDINALITY AS r(m, ord)
    )
    SELECT CASE WHEN count(*) > 0 AND bool_and(length(word) = 1) AND position('.' in value) > 0
                THEN string_agg(upper(word), '' ORDER BY ord)
                ELSE coalesce(string_agg(left(upper(word), 1), '' ORDER BY ord)
                    FILTER (WHERE upper(word) NOT IN ('DE','DA','DO','DAS','DOS','E')), '') END
    FROM parts
) AS conversion(converted)
 GROUP BY campo
)
SELECT campos.campo, coalesce(contagem.registros, 0) AS registros_que_mudariam
FROM campos LEFT JOIN contagem USING (campo) ORDER BY campos.campo;
