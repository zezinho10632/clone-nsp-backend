package com.nsp.dashboard.migration

import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Test
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName
import java.security.MessageDigest
import kotlin.test.assertEquals

@Testcontainers
class SurgeryHhSep2026MigrationTest {
    companion object {
        @Container @JvmStatic val postgres = PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"))
    }

    private fun md5(value: String) = MessageDigest.getInstance("MD5").digest(value.toByteArray()).joinToString("") { "%02x".format(it) }

    /** Banco novo na versão 21, com dados fictícios: [hhSep] checklists HH/2026-09 e controles em outros meses/setores. */
    private fun databaseAt21(name: String, hhSep: Int): Pair<DriverManagerDataSource, JdbcTemplate> {
        JdbcTemplate(DriverManagerDataSource(postgres.jdbcUrl, postgres.username, postgres.password)).execute("CREATE DATABASE $name")
        val source = DriverManagerDataSource(postgres.jdbcUrl.replace("/${postgres.databaseName}", "/$name"), postgres.username, postgres.password)
        Flyway.configure().dataSource(source).target("21").load().migrate()
        val jdbc = JdbcTemplate(source)
        fun insert(id: String, competence: String, sector: String) = jdbc.update(
            "INSERT INTO surgery_checklists(id,competence,origin,sector,initials,answers,collaborators,created_by_name) VALUES (?,?,'sistema',?,'AB','{\"nome\":\"SIM\"}','{\"cirurgiao\":\"Fictício\"}','Autora Fictícia')",
            id, competence, sector)
        (1..hhSep).forEach { insert("FIC-HH-SET-$it", "2026-09", "HH") }
        (1..7).forEach { insert("FIC-CC-SET-$it", "2026-09", "CC") }
        (1..5).forEach { insert("FIC-HH-AGO-$it", "2026-08", "HH") }
        (1..5).forEach { insert("FIC-HH-OUT-$it", "2026-10", "HH") }
        jdbc.update("INSERT INTO surgery_checklists(id,competence,origin,sector,answers) VALUES ('FIC-SEM-SETOR','2026-09','sistema',NULL,'{}')")
        return source to jdbc
    }

    private fun ids(jdbc: JdbcTemplate) = jdbc.queryForList("SELECT id FROM surgery_checklists ORDER BY id", String::class.java)

    @Test fun `com 46 em set 2026 do Hospital do Homem sobram 25 e o resto fica intacto`() {
        val (source, jdbc) = databaseAt21("cirurgia_46", 46)
        val before = ids(jdbc)
        val hh = (1..46).map { "FIC-HH-SET-$it" }
        val expectedRemoved = hh.sortedWith(compareBy({ md5(it) }, { it })).take(21)
        val snapshotOthers = jdbc.queryForObject("SELECT jsonb_object_agg(id,(to_jsonb(t) - 'screen_edited_at'))::text FROM surgery_checklists t WHERE id NOT IN (${expectedRemoved.joinToString { "'$it'" }})", String::class.java)

        Flyway.configure().dataSource(source).load().migrate()

        assertEquals(before.size - 21, ids(jdbc).size)
        assertEquals(before - expectedRemoved.toSet(), ids(jdbc))
        assertEquals(25, jdbc.queryForObject("SELECT count(*) FROM surgery_checklists WHERE sector='HH' AND competence='2026-09'", Int::class.java))
        assertEquals(7, jdbc.queryForObject("SELECT count(*) FROM surgery_checklists WHERE sector='CC' AND competence='2026-09'", Int::class.java))
        assertEquals(5, jdbc.queryForObject("SELECT count(*) FROM surgery_checklists WHERE sector='HH' AND competence='2026-08'", Int::class.java))
        assertEquals(5, jdbc.queryForObject("SELECT count(*) FROM surgery_checklists WHERE sector='HH' AND competence='2026-10'", Int::class.java))
        assertEquals(snapshotOthers, jdbc.queryForObject("SELECT jsonb_object_agg(id,(to_jsonb(t) - 'screen_edited_at'))::text FROM surgery_checklists t", String::class.java))
        // Rodar de novo (já com 25) não exclui nada.
        Flyway.configure().dataSource(source).load().migrate()
        assertEquals(25, jdbc.queryForObject("SELECT count(*) FROM surgery_checklists WHERE sector='HH' AND competence='2026-09'", Int::class.java))
    }

    @Test fun `com contagem diferente de 46 nada muda e a migration nao falha`() {
        for ((name, count) in listOf("cirurgia_45" to 45, "cirurgia_47" to 47, "cirurgia_0" to 0)) {
            val (source, jdbc) = databaseAt21(name, count)
            val snapshot = jdbc.queryForObject("SELECT coalesce(jsonb_object_agg(id,(to_jsonb(t) - 'screen_edited_at')),'{}'::jsonb)::text FROM surgery_checklists t", String::class.java)
            Flyway.configure().dataSource(source).load().migrate()
            assertEquals(snapshot, jdbc.queryForObject("SELECT coalesce(jsonb_object_agg(id,(to_jsonb(t) - 'screen_edited_at')),'{}'::jsonb)::text FROM surgery_checklists t", String::class.java), name)
        }
    }
}
