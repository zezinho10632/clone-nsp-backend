package com.nsp.dashboard.migration

import com.nsp.dashboard.surgery.adapter.persistence.SurgeryPersistenceAdapter
import com.nsp.dashboard.surgery.domain.SurgeryCatalog
import com.nsp.dashboard.surgery.domain.SurgeryFilter
import com.nsp.dashboard.surgery.domain.SurgeryStatisticsCalculator
import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Test
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName
import tools.jackson.databind.ObjectMapper
import kotlin.test.assertEquals

@Testcontainers
class SurgeryClear202610MigrationTest {
    companion object {
        @Container @JvmStatic val postgres = PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"))
    }

    /** Banco na V29; dados exclusivamente fictícios, das duas origens e com datas fora da competência. */
    private fun databaseAt29(name: String, hh: Int, cc: Int): Pair<DriverManagerDataSource, JdbcTemplate> {
        JdbcTemplate(DriverManagerDataSource(postgres.jdbcUrl, postgres.username, postgres.password)).execute("CREATE DATABASE $name")
        val source = DriverManagerDataSource(postgres.jdbcUrl.replace("/${postgres.databaseName}", "/$name"), postgres.username, postgres.password)
        Flyway.configure().dataSource(source).target("29").load().migrate()
        val jdbc = JdbcTemplate(source)
        val completeAnswers = ObjectMapper().writeValueAsString(SurgeryCatalog.questions.associate { it.key to "SIM" })
        fun insert(id: String, competence: String, sector: String?, origin: String, answers: String = "{}") = jdbc.update(
            """INSERT INTO surgery_checklists(id,competence,sector,origin,unit,procedure_date,collection_date,initials,answers,collaborators)
                VALUES (?,?,?,?, 'HOSPITAL DO HOMEM','2026-11-01','2026-11-02','AB',?::jsonb,'{"cirurgiao":"Profissional Fictício"}')""",
            id, competence, sector, origin, answers)
        for ((sector, count) in listOf("HH" to hh, "CC" to cc)) {
            (1..count).forEach {
                insert("FIC-$sector-OUT-$it", "2026-10", sector, if (it % 2 == 0) "planilha" else "sistema",
                    when (it % 3) { 0 -> completeAnswers; 1 -> "{}"; else -> """{"nome":"SIM","alergia":"NÃO"}""" })
            }
            for (month in listOf("2026-09", "2026-11", "2025-10")) {
                insert("FIC-$sector-$month", month, sector, "planilha")
            }
        }
        insert("FIC-SEM-SETOR", "2026-10", null, "sistema")
        jdbc.update("INSERT INTO birth_checklists(id,competence,origin,answers) VALUES ('FIC-PARTO','2026-10','sistema','{}')")
        jdbc.update("""INSERT INTO audit_logs(id,user_id,user_email,user_name,action,resource,details,created_at)
            VALUES ('00000000-0000-0000-0000-000000000030','00000000-0000-0000-0000-000000000001',
            'autora@example.invalid','Autora Fictícia','SURGERY_CREATE','SurgeryChecklist','FIC-HH-OUT-1','2026-10-01T12:00:00Z')""")
        // Confere a contagem pela mesma leitura e cálculo usados pela Central, sem inferir mês pelas datas.
        val stats = SurgeryStatisticsCalculator.calculate(
            SurgeryPersistenceAdapter(NamedParameterJdbcTemplate(source), ObjectMapper()).list(),
            SurgeryFilter(from = "2026-10", to = "2026-10"))
        assertEquals(hh, stats.hh)
        assertEquals(cc, stats.cc)
        assertEquals(hh + cc + 1, stats.total)
        assertEquals(hh / 3 + cc / 3, stats.complete)
        return source to jdbc
    }

    private fun snapshot(jdbc: JdbcTemplate, table: String, where: String = "true") = jdbc.queryForObject(
        "SELECT coalesce(jsonb_object_agg(id,(to_jsonb(t) - 'screen_edited_at')),'{}'::jsonb)::text FROM $table t WHERE $where", String::class.java)

    private fun verify(name: String, hh: Int, cc: Int) {
        val (source, jdbc) = databaseAt29(name, hh, cc)
        val removedSectors = listOfNotNull("HH".takeIf { hh == 33 }, "CC".takeIf { cc == 35 })
        val preserved = snapshot(jdbc, "surgery_checklists",
            if (removedSectors.isEmpty()) "true" else
                "NOT (competence='2026-10' AND coalesce(sector,'') IN (${removedSectors.joinToString { "'$it'" }}))")
        val audit = snapshot(jdbc, "audit_logs")
        val birth = snapshot(jdbc, "birth_checklists")

        Flyway.configure().dataSource(source).load().migrate()

        assertEquals(preserved, snapshot(jdbc, "surgery_checklists"))
        for ((sector, expected) in listOf("HH" to if (hh == 33) 0 else hh, "CC" to if (cc == 35) 0 else cc)) {
            assertEquals(expected, jdbc.queryForObject(
                "SELECT count(*) FROM surgery_checklists WHERE competence='2026-10' AND sector=?", Int::class.java, sector))
        }
        assertEquals(audit, snapshot(jdbc, "audit_logs"))
        assertEquals(birth, snapshot(jdbc, "birth_checklists"))
        // Mesmo executado novamente diretamente, o SQL não remove os registros preservados.
        jdbc.execute(checkNotNull(javaClass.getResource("/db/migration/V30__surgery_clear_2026_10.sql")).readText())
        assertEquals(preserved, snapshot(jdbc, "surgery_checklists"))
    }

    @Test fun `33 HH e 35 CC somem somente em outubro de 2026`() = verify("cirurgia_out_33_35", 33, 35)
    @Test fun `HH com 32 fica intacto e CC com 35 e apagado`() = verify("cirurgia_out_32_35", 32, 35)
    @Test fun `CC com 36 fica intacto e HH com 33 e apagado`() = verify("cirurgia_out_33_36", 33, 36)
    @Test fun `ambas as contagens divergentes nao apagam nada`() = verify("cirurgia_out_32_36", 32, 36)
}
