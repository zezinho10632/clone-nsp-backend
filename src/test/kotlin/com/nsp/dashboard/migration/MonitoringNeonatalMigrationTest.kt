package com.nsp.dashboard.migration

import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Test
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName
import tools.jackson.module.kotlin.jacksonObjectMapper
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertEquals

@Testcontainers
class MonitoringNeonatalMigrationTest {
    companion object {
        @Container @JvmStatic val postgres = PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"))
    }
    private val mapper = jacksonObjectMapper()
    private val audit = "SELECT count(*) FROM audit_logs WHERE resource = 'MonitoringFields' AND user_name = 'Sistema' AND details LIKE 'Neonatal: perfil de perguntas criado%'"

    private fun databaseAt25(name: String): Pair<DriverManagerDataSource, JdbcTemplate> {
        JdbcTemplate(DriverManagerDataSource(postgres.jdbcUrl, postgres.username, postgres.password)).execute("CREATE DATABASE $name")
        val source = DriverManagerDataSource(postgres.jdbcUrl.replace("/${postgres.databaseName}", "/$name"), postgres.username, postgres.password)
        Flyway.configure().dataSource(source).target("25").load().migrate()
        return source to JdbcTemplate(source)
    }
    private fun payload(jdbc: JdbcTemplate, version: Int) = mapper.readTree(jdbc.queryForObject("SELECT payload::text FROM monitoring_field_versions WHERE version = $version", String::class.java)!!)
    private fun keys(node: tools.jackson.databind.JsonNode, active: Boolean? = null) = node.toList().filter { active == null || it["active"].asBoolean() == active }.map { it["key"].asString() }

    @Test fun `cria o perfil neonatal numa nova versao, sem mexer no padrao, e nao repete`() {
        val (source, jdbc) = databaseAt25("neonatal_novo")
        val before = jdbc.queryForObject("SELECT payload::text FROM monitoring_field_versions WHERE version = 2", String::class.java)
        val standard = payload(jdbc, 2)["metas"]
        Flyway.configure().dataSource(source).load().migrate()

        assertEquals(3, jdbc.queryForObject("SELECT max(version) FROM monitoring_field_versions", Int::class.java))
        assertEquals(before, jdbc.queryForObject("SELECT payload::text FROM monitoring_field_versions WHERE version = 2", String::class.java), "a versão antiga não muda")
        val latest = payload(jdbc, 3)
        assertEquals(3, latest["version"].asInt()); assertEquals(true, latest["updatedBy"].isNull)
        assertEquals(standard, latest["metas"], "o padrão fica igual")
        val neonatal = latest["neonatal"]
        assertEquals(listOf("01", "02", "03", "06", "07", "71"), neonatal.propertyNames().toList().sorted())
        assertEquals(listOf("apresentam", "testes", "amamentacao_ordenha", "vacinas", "licencas_beneficios", "cuidados_seguros_rn", "uso_sog_sng", "preparo_alta"), keys(neonatal["02"], true))
        assertEquals(listOf("boletim", "bioimagem", "mudanca"), keys(neonatal["02"], false))
        assertEquals(true, neonatal["02"].toList().filter { it["active"].asBoolean() }.all { it["type"].asString() == "yn" && it["percentage"].asBoolean() })
        assertEquals(listOf("Escala de PEWS na admissão", "Escala de PEWS diária"), neonatal["06"].toList().filter { it["key"].asString() in setOf("mews_adm", "mews_dia") }.map { it["text"].asString() })
        assertEquals(listOf("lesao_mamas", "mamas_turgidas", "edemas", "fototerapia", "ferida_operatoria", "orientacao_amamentacao"), keys(neonatal["71"]))
        listOf("01", "03", "07").forEach { assertEquals(standard[it], neonatal[it], it) }
        assertEquals(1, jdbc.queryForObject(audit, Int::class.java))

        // Segunda execução do mesmo script: nada muda.
        jdbc.execute(Files.readString(Path.of("src/main/resources/db/migration/V26__monitoring_neonatal_profile.sql")))
        assertEquals(3, jdbc.queryForObject("SELECT max(version) FROM monitoring_field_versions", Int::class.java))
        assertEquals(1, jdbc.queryForObject(audit, Int::class.java))
    }

    @Test fun `configuracao padrao ja editada pela gestao e preservada`() {
        val (source, jdbc) = databaseAt25("neonatal_editado")
        jdbc.update("""INSERT INTO monitoring_field_versions SELECT 3, jsonb_set(jsonb_set(payload, '{version}', '3'),
            '{metas,02}', (payload->'metas'->'02') || '[{"key":"extra_ficticia","text":"Pergunta fictícia","type":"yn","percentage":true,"options":[],"active":true,"optional":false,"group":null,"when":null,"locked":false}]'::jsonb)
            FROM monitoring_field_versions WHERE version = 2""")
        Flyway.configure().dataSource(source).load().migrate()
        assertEquals(4, jdbc.queryForObject("SELECT max(version) FROM monitoring_field_versions", Int::class.java))
        val latest = payload(jdbc, 4)
        assertEquals(listOf("apresentam", "boletim", "bioimagem", "mudanca", "extra_ficticia"), keys(latest["metas"]["02"]))
        // A pergunta própria da gestão no padrão fica no neonatal, desativada.
        assertEquals(listOf("boletim", "bioimagem", "mudanca", "extra_ficticia"), keys(latest["neonatal"]["02"], false))
    }
}
