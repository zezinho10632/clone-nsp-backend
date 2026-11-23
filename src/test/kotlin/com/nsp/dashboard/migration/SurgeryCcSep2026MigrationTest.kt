package com.nsp.dashboard.migration

import com.nsp.dashboard.surgery.domain.SurgeryCatalog
import com.nsp.dashboard.surgery.domain.SurgeryChecklist
import com.nsp.dashboard.surgery.domain.SurgeryRules
import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Test
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName
import tools.jackson.databind.ObjectMapper
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Testcontainers
class SurgeryCcSep2026MigrationTest {
    companion object {
        @Container @JvmStatic val postgres = PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"))
    }

    private val mapper = ObjectMapper()
    private val allYes = SurgeryCatalog.questions.associate { it.key to "SIM" }
    private fun record(id: String, answers: Map<String, String>, sector: String? = "CC", competence: String = "2026-09") =
        SurgeryChecklist(id, competence, if (id.hashCode() % 2 == 0) "planilha" else "sistema", sector = sector,
            initials = "AB", answers = answers, collaborators = mapOf("cirurgiao" to "Profissional Fictício"))

    /** Banco novo na V28; nenhuma fixture vem de dados reais. */
    private fun databaseAt28(name: String, records: List<SurgeryChecklist>): Pair<DriverManagerDataSource, JdbcTemplate> {
        JdbcTemplate(DriverManagerDataSource(postgres.jdbcUrl, postgres.username, postgres.password)).execute("CREATE DATABASE $name")
        val source = DriverManagerDataSource(postgres.jdbcUrl.replace("/${postgres.databaseName}", "/$name"), postgres.username, postgres.password)
        Flyway.configure().dataSource(source).target("28").load().migrate()
        val jdbc = JdbcTemplate(source)
        records.forEach { r ->
            jdbc.update("INSERT INTO surgery_checklists(id,competence,origin,sector,initials,answers,collaborators) VALUES (?,?,?,?,?,?::jsonb,?::jsonb)",
                r.id, r.competence, r.origin, r.sector, r.initials, mapper.writeValueAsString(r.answers), mapper.writeValueAsString(r.collaborators))
        }
        // Controles em outras tabelas e trilha imutável, com referência fictícia ao checklist que sairá.
        jdbc.update("INSERT INTO birth_checklists(id,competence,origin,answers) VALUES ('FIC-PARTO','2026-09','sistema','{}')")
        jdbc.update("""INSERT INTO audit_logs(id,user_id,user_email,user_name,action,resource,details,created_at)
            VALUES ('00000000-0000-0000-0000-000000000029','00000000-0000-0000-0000-000000000001',
            'autora@example.invalid','Autora Fictícia','SURGERY_CREATE','SurgeryChecklist','FIC-COMPLETO-0','2026-09-01T12:00:00Z')""")
        return source to jdbc
    }

    private fun snapshot(jdbc: JdbcTemplate, table: String, where: String = "true") = jdbc.queryForObject(
        "SELECT coalesce(jsonb_object_agg(id,(to_jsonb(t) - 'screen_edited_at')),'{}'::jsonb)::text FROM $table t WHERE $where", String::class.java)

    private fun controls() = listOf(
        record("FIC-HH", allYes, "HH"), record("FIC-SEM-SETOR", allYes, null),
        record("FIC-AGO", allYes, competence = "2026-08"), record("FIC-OUT", allYes, competence = "2026-10"))

    private fun completeVariants(): List<Map<String, String>> {
        val conditional = SurgeryCatalog.questions.filter { it.whenCondition != null }
        return listOf(allYes, allYes.mapValues { "NÃO" }, allYes.mapValues { "NÃO SE APLICA" }, allYes.mapValues { " " }) +
            conditional.flatMap { q ->
                listOf("NÃO", "NÃO SE APLICA", "sim", " ").map { parentValue ->
                    (allYes - q.key) + (q.whenCondition!!.key to parentValue)
                }
            }
    }

    @Test fun `49 com 24 completos preserva exatamente os 25 em andamento e os controles`() {
        val variants = completeVariants()
        // Duas rodadas cobrem todos os campos ausentes e vazios, incluindo info, assinaturas e condicionais ativas.
        for ((batch, questions) in SurgeryCatalog.questions.chunked(25).withIndex()) {
            val complete = (0 until 24).map { record("FIC-COMPLETO-$it", variants[(it + batch * 24) % variants.size]) }
            val partial = (0 until 25).map { i ->
                val q = questions[i % questions.size]
                record("FIC-ANDAMENTO-$i", if (i % 2 == 0) allYes - q.key else allYes + (q.key to ""))
            }
            complete.forEach { assertTrue(SurgeryRules.isComplete(it), it.id) }
            partial.forEach { assertFalse(SurgeryRules.isComplete(it), it.id) }
            val (source, jdbc) = databaseAt28("cirurgia_cc_49_$batch", complete + partial + controls())
            val preserved = snapshot(jdbc, "surgery_checklists", "id NOT LIKE 'FIC-COMPLETO-%'")
            val audit = snapshot(jdbc, "audit_logs")
            val birth = snapshot(jdbc, "birth_checklists")

            Flyway.configure().dataSource(source).load().migrate()

            assertEquals(preserved, snapshot(jdbc, "surgery_checklists"))
            assertEquals(25, jdbc.queryForObject("SELECT count(*) FROM surgery_checklists WHERE sector='CC' AND competence='2026-09'", Int::class.java))
            assertEquals(audit, snapshot(jdbc, "audit_logs"))
            assertEquals(birth, snapshot(jdbc, "birth_checklists"))
            // Mesmo reaplicada diretamente, a trava protege os 25 restantes.
            jdbc.execute(checkNotNull(javaClass.getResource("/db/migration/V29__surgery_cc_sep_2026_keep_in_progress_25.sql")).readText())
            assertEquals(preserved, snapshot(jdbc, "surgery_checklists"))
        }
    }

    @Test fun `48 ou 49 com 23 completos e 26 em andamento nao apaga nada`() {
        for ((completed, partial) in listOf(24 to 24, 23 to 26, 25 to 24, 0 to 0)) {
            val rows = (0 until completed).map { record("FIC-COMPLETO-$it", allYes) } +
                (0 until partial).map { record("FIC-ANDAMENTO-$it", emptyMap()) } + controls()
            val (source, jdbc) = databaseAt28("cirurgia_cc_${completed}_$partial", rows)
            val before = snapshot(jdbc, "surgery_checklists")
            val audit = snapshot(jdbc, "audit_logs")
            val birth = snapshot(jdbc, "birth_checklists")

            Flyway.configure().dataSource(source).load().migrate()

            assertEquals(before, snapshot(jdbc, "surgery_checklists"))
            assertEquals(audit, snapshot(jdbc, "audit_logs"))
            assertEquals(birth, snapshot(jdbc, "birth_checklists"))
        }
    }
}
