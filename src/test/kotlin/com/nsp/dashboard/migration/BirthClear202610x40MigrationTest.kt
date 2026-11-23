package com.nsp.dashboard.migration

import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Test
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName
import kotlin.test.assertEquals

@Testcontainers
class BirthClear202610x40MigrationTest {
    companion object {
        @Container @JvmStatic val postgres = PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"))
    }

    /** Banco novo na versão 26, com dados fictícios: [oct] checklists em 2026-10 (metade da planilha, metade da tela) e [sep] em 2026-09. */
    private fun databaseAt26(name: String, oct: Int, sep: Int): Pair<DriverManagerDataSource, JdbcTemplate> {
        JdbcTemplate(DriverManagerDataSource(postgres.jdbcUrl, postgres.username, postgres.password)).execute("CREATE DATABASE $name")
        val source = DriverManagerDataSource(postgres.jdbcUrl.replace("/${postgres.databaseName}", "/$name"), postgres.username, postgres.password)
        Flyway.configure().dataSource(source).target("26").load().migrate()
        val jdbc = JdbcTemplate(source)
        fun insert(id: String, competence: String, origin: String) = jdbc.update(
            "INSERT INTO birth_checklists(id,competence,origin,initials,answers,responsible,created_by_name) VALUES (?,?,?,'AB','{\"nome_ig\":\"SIM\"}','Responsável Fictícia','Autora Fictícia')",
            id, competence, origin)
        (1..oct).forEach { insert("FIC-OUT-$it", "2026-10", if (it % 2 == 0) "planilha" else "sistema") }
        (1..sep).forEach { insert("FIC-SET-$it", "2026-09", "sistema") }
        return source to jdbc
    }

    private fun snapshot(jdbc: JdbcTemplate) = jdbc.queryForObject("SELECT coalesce(jsonb_object_agg(id,(to_jsonb(t) - 'screen_edited_at')),'{}'::jsonb)::text FROM birth_checklists t", String::class.java)

    private fun count(jdbc: JdbcTemplate, where: String = "true") =
        jdbc.queryForObject("SELECT count(*) FROM birth_checklists WHERE $where", Int::class.java)

    @Test fun `com 40 em out 2026 todos somem e os 3 de set 2026 ficam intactos`() {
        val (source, jdbc) = databaseAt26("parto_40", 40, 3)
        val september = jdbc.queryForObject("SELECT jsonb_object_agg(id,(to_jsonb(t) - 'screen_edited_at'))::text FROM birth_checklists t WHERE competence='2026-09'", String::class.java)

        Flyway.configure().dataSource(source).load().migrate()

        assertEquals(0, count(jdbc, "competence='2026-10'"))
        assertEquals(3, count(jdbc))
        assertEquals(september, snapshot(jdbc))
    }

    @Test fun `com 39 em out 2026 nada e apagado e a migration nao falha`() {
        val (source, jdbc) = databaseAt26("parto_39", 39, 3)
        val before = snapshot(jdbc)

        Flyway.configure().dataSource(source).load().migrate()

        assertEquals(42, count(jdbc))
        assertEquals(before, snapshot(jdbc))
    }

    @Test fun `V27 e V28 em sequencia com 40 - a V27 nao apaga e a V28 apaga`() {
        val (source, jdbc) = databaseAt26("parto_27_28", 40, 3)

        Flyway.configure().dataSource(source).target("27").load().migrate()
        assertEquals(43, count(jdbc))
        assertEquals(40, count(jdbc, "competence='2026-10'"))

        Flyway.configure().dataSource(source).load().migrate()
        assertEquals(0, count(jdbc, "competence='2026-10'"))
        assertEquals(3, count(jdbc, "competence='2026-09'"))
    }
}
