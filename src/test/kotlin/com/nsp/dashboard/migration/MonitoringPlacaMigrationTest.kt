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
class MonitoringPlacaMigrationTest {
    companion object {
        @Container @JvmStatic val postgres = PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"))
    }
    private val mapper = jacksonObjectMapper()
    private val audit = "SELECT count(*) FROM audit_logs WHERE resource = 'MonitoringFields' AND details = 'M01: nova pergunta \"Placa de identificação correta\"'"

    private fun databaseAt23(name: String): Pair<DriverManagerDataSource, JdbcTemplate> {
        JdbcTemplate(DriverManagerDataSource(postgres.jdbcUrl, postgres.username, postgres.password)).execute("CREATE DATABASE $name")
        val source = DriverManagerDataSource(postgres.jdbcUrl.replace("/${postgres.databaseName}", "/$name"), postgres.username, postgres.password)
        Flyway.configure().dataSource(source).target("23").load().migrate()
        return source to JdbcTemplate(source)
    }
    private fun keys(jdbc: JdbcTemplate, version: Int): List<String> {
        val json = jdbc.queryForObject("SELECT payload::text FROM monitoring_field_versions WHERE version = $version", String::class.java)!!
        return mapper.readTree(json)["metas"]["01"].toList().map { it["key"].asString() }
    }

    @Test fun `acrescenta a placa apos a pulseira de alergia numa nova versao e nao repete`() {
        val (source, jdbc) = databaseAt23("placa_nova")
        val before = jdbc.queryForObject("SELECT payload::text FROM monitoring_field_versions WHERE version = 1", String::class.java)
        Flyway.configure().dataSource(source).target("24").load().migrate()

        assertEquals(2, jdbc.queryForObject("SELECT max(version) FROM monitoring_field_versions", Int::class.java))
        assertEquals(before, jdbc.queryForObject("SELECT payload::text FROM monitoring_field_versions WHERE version = 1", String::class.java), "a versão antiga não muda")
        assertEquals(listOf("pulseira", "pulseira_correta", "pulseira_queda", "pulseira_alergia", "placa_identificacao", "tipo", "obs"), keys(jdbc, 2))
        val payload = mapper.readTree(jdbc.queryForObject("SELECT payload::text FROM monitoring_field_versions WHERE version = 2", String::class.java))
        assertEquals(2, payload["version"].asInt()); assertEquals(true, payload["updatedBy"].isNull)
        val placa = payload["metas"]["01"].single { it["key"].asString() == "placa_identificacao" }
        assertEquals("Placa de identificação correta", placa["text"].asString()); assertEquals("yn", placa["type"].asString())
        assertEquals(true, placa["percentage"].asBoolean()); assertEquals(true, placa["active"].asBoolean()); assertEquals(false, placa["locked"].asBoolean())
        assertEquals(1, jdbc.queryForObject(audit, Int::class.java))

        // Segunda execução do mesmo script: nada muda.
        jdbc.execute(Files.readString(Path.of("src/main/resources/db/migration/V24__monitoring_placa_identificacao.sql")))
        assertEquals(2, jdbc.queryForObject("SELECT max(version) FROM monitoring_field_versions", Int::class.java))
        assertEquals(1, jdbc.queryForObject(audit, Int::class.java))
    }

    @Test fun `configuracao ja editada e preservada e chave existente nao e duplicada`() {
        val (source, jdbc) = databaseAt23("placa_editada")
        // Versão 2 editada pela gestão (fictícia): pergunta própria no fim e outra pergunta já com a chave da placa.
        jdbc.update("""INSERT INTO monitoring_field_versions SELECT 2, jsonb_set(jsonb_set(payload, '{version}', '2'),
            '{metas,01}', (payload->'metas'->'01') || '[{"key":"extra_ficticia","text":"Pergunta fictícia","type":"yn","percentage":true,"options":[],"active":true,"optional":false,"group":null,"when":null,"locked":false}]'::jsonb)
            FROM monitoring_field_versions WHERE version = 1""")
        Flyway.configure().dataSource(source).target("24").load().migrate()
        assertEquals(3,jdbc.queryForObject("SELECT max(version) FROM monitoring_field_versions", Int::class.java))
        assertEquals(listOf("pulseira", "pulseira_correta", "pulseira_queda", "pulseira_alergia", "placa_identificacao", "tipo", "obs", "extra_ficticia"), keys(jdbc, 3))

        val (source2, jdbc2) = databaseAt23("placa_ja_existe")
        jdbc2.update("""INSERT INTO monitoring_field_versions SELECT 2, jsonb_set(jsonb_set(payload, '{version}', '2'),
            '{metas,01}', (payload->'metas'->'01') || '[{"key":"placa_identificacao","text":"Placa (texto da gestão)","type":"yn","percentage":false,"options":[],"active":false,"optional":false,"group":null,"when":null,"locked":false}]'::jsonb)
            FROM monitoring_field_versions WHERE version = 1""")
        Flyway.configure().dataSource(source2).target("24").load().migrate()
        assertEquals(2, jdbc2.queryForObject("SELECT max(version) FROM monitoring_field_versions", Int::class.java))
        assertEquals(0, jdbc2.queryForObject(audit, Int::class.java))
    }
}
