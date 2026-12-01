package com.nsp.dashboard.migration

import com.nsp.dashboard.reporting.adapter.persistence.DashboardGoalPersistenceAdapter
import com.nsp.dashboard.reporting.domain.DashboardGoal
import com.nsp.dashboard.reporting.domain.DashboardGoalIndicator
import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Test
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** V41: as metas que o front tinha como constante viram linhas "desde sempre"; nenhum número do Dashboard muda e nenhum dado é tocado. */
@Testcontainers
class DashboardGoalsMigrationTest {
    companion object {
        @Container @JvmStatic val postgres = PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"))
    }
    private val today = mapOf("completeWristband" to 90, "patientCommunication" to 80, "medicationIdentified" to 90, "handHygieneAdherence" to 90,
        "fallRiskAssessmentAdmission" to 95, "fallRiskAssessment" to 80, "pressureInjuryRiskAssessmentAdmission" to 95, "pressureInjuryRiskAssessment" to 80)

    @Test fun `a V41 grava os valores de hoje desde sempre, so o ADMIN gerencia e nada existente muda`() {
        JdbcTemplate(DriverManagerDataSource(postgres.jdbcUrl, postgres.username, postgres.password)).execute("CREATE DATABASE metas")
        val source = DriverManagerDataSource(postgres.jdbcUrl.replace("/${postgres.databaseName}", "/metas"), postgres.username, postgres.password)
        Flyway.configure().dataSource(source).target("37").load().migrate()
        val jdbc = JdbcTemplate(source)
        val sector = UUID.randomUUID()
        jdbc.update("INSERT INTO sectors(id, name, active, created_at, updated_at) VALUES (?, 'Unidade Fictícia', true, now(), now())", sector)
        val before = jdbc.queryForObject("SELECT count(*) FROM sectors", Int::class.java)
        val permissionsBefore = jdbc.queryForObject("SELECT count(*) FROM permissions", Int::class.java)!!

        Flyway.configure().dataSource(source).load().migrate()

        assertEquals(before, jdbc.queryForObject("SELECT count(*) FROM sectors", Int::class.java))
        assertEquals(today, jdbc.query("SELECT indicator, goal FROM dashboard_goals WHERE valid_from IS NULL") { rs, _ -> rs.getString(1) to rs.getInt(2) }.toMap())
        assertEquals(8, jdbc.queryForObject("SELECT count(*) FROM dashboard_goals", Int::class.java))
        assertEquals(8, jdbc.queryForObject("SELECT count(*) FROM dashboard_goals WHERE changed_by IS NULL AND changed_by_name = 'Sistema'", Int::class.java))
        assertEquals(permissionsBefore + 1, jdbc.queryForObject("SELECT count(*) FROM permissions", Int::class.java))
        assertEquals(listOf("DASHBOARD_GOALS_MANAGE:ADMIN"), jdbc.queryForList("""SELECT p.name || ':' || coalesce(rp.role, '-') FROM permissions p
            LEFT JOIN role_permissions rp ON rp.permission_id = p.id WHERE p.name = 'DASHBOARD_GOALS_MANAGE'""", String::class.java))

        // Pela porta: em qualquer mês as metas em vigor são as de hoje; início novo acrescenta, o mesmo início substitui.
        val repository = DashboardGoalPersistenceAdapter(NamedParameterJdbcTemplate(source))
        for (month in listOf("2000-01", "2025-01", "2026-12", "2031-06"))
            assertEquals(today, repository.all().at(month).mapKeys { it.key.key }.mapValues { it.value.value }, month)
        fun goal(value: Int, from: String) = DashboardGoal(DashboardGoalIndicator.PATIENT_COMMUNICATION, value, from, null, "Pessoa Fictícia", Instant.parse("2026-12-01T12:00:00Z"))
        repository.save(goal(85, "2027-01")); repository.save(goal(88, "2027-01")); repository.save(goal(70, "2027-06"))
        val after = repository.all()
        assertEquals(listOf(80, 88, 70), after.history(DashboardGoalIndicator.PATIENT_COMMUNICATION).map { it.value })
        assertEquals(80, after.inForce(DashboardGoalIndicator.PATIENT_COMMUNICATION, "2026-12")?.value)
        assertEquals(88, after.inForce(DashboardGoalIndicator.PATIENT_COMMUNICATION, "2027-05")?.value)
        assertTrue(DashboardGoalIndicator.entries.filter { it != DashboardGoalIndicator.PATIENT_COMMUNICATION }.all { after.history(it).size == 1 })
    }
}
