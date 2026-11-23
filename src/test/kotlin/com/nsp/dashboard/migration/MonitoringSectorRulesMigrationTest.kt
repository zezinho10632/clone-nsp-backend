package com.nsp.dashboard.migration

import com.nsp.dashboard.monitoring.adapter.persistence.MonitoringPersistenceAdapter
import com.nsp.dashboard.monitoring.domain.MonitoringSectorRule
import com.nsp.dashboard.monitoring.domain.MonitoringSectorRuleKind
import com.nsp.dashboard.monitoring.domain.MonitoringProfiles
import com.nsp.dashboard.monitoring.domain.legacyUnitRules
import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Test
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName
import tools.jackson.databind.json.JsonMapper
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals

/** V35: as regras que o código aplicava pelo nome viram linhas, sem mudar o que vale para nenhuma unidade em nenhum mês. */
@Testcontainers
class MonitoringSectorRulesMigrationTest {
    companion object {
        @Container @JvmStatic val postgres = PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"))
    }
    private val names = listOf("UTI NEONATAL", "Uti  Neonatal Fictícia", "Ucinco", "UCINCA", "3A", "3 b", "3B Fictícia", "UTI Geral Fictícia", "Uti Cirúrgica",
        "SALA UTI-2", "Utilidades Fictícias", "Enfermaria Fictícia", "CUTI")
    private val months = listOf("2025-01", "2026-09", "2026-10", "2026-11", "2027-03")

    @Test fun `regras gravadas valem igual ao codigo antigo em todos os meses e mudar uma nao mexe no passado`() {
        JdbcTemplate(DriverManagerDataSource(postgres.jdbcUrl, postgres.username, postgres.password)).execute("CREATE DATABASE regras")
        val source = DriverManagerDataSource(postgres.jdbcUrl.replace("/${postgres.databaseName}", "/regras"), postgres.username, postgres.password)
        Flyway.configure().dataSource(source).target("34").load().migrate()
        val jdbc = JdbcTemplate(source)
        val sectors = names.associateBy { UUID.randomUUID() }
        sectors.forEach { (id, name) -> jdbc.update("INSERT INTO sectors(id, name, active, created_at, updated_at) VALUES (?, ?, true, now(), now())", id, name) }

        Flyway.configure().dataSource(source).load().migrate()

        val repository = MonitoringPersistenceAdapter(NamedParameterJdbcTemplate(source), JsonMapper.builder().build())
        val rules = repository.sectorRules()
        for ((id, name) in sectors) for (month in months)
            assertEquals(legacyUnitRules(name, month), rules.of(id, name, month), "$name em $month")
        // Toda unidade existente sai com o tipo definido: nenhuma fica "a conferir".
        assertEquals(names.size, jdbc.queryForObject("SELECT count(*) FROM monitoring_sector_rules WHERE rule = 'UNIT_TYPE'", Int::class.java))

        // Gravar pela porta: início novo acrescenta, o mesmo início substitui.
        val ward = sectors.entries.single { it.value == "Enfermaria Fictícia" }.key
        fun rule(value: String, from: String) = MonitoringSectorRule(ward, MonitoringSectorRuleKind.QUESTION_PROFILE, value, from, null, "Pessoa Fictícia", Instant.parse("2026-11-22T12:00:00Z"))
        repository.saveSectorRule(rule(MonitoringProfiles.neonatal, "2026-12"))
        repository.saveSectorRule(rule(MonitoringProfiles.standard, "2026-12"))
        repository.saveSectorRule(rule(MonitoringProfiles.neonatal, "2027-01"))
        val after = repository.sectorRules()
        assertEquals(listOf("2026-12" to MonitoringProfiles.standard, "2027-01" to MonitoringProfiles.neonatal),
            after.history(ward, MonitoringSectorRuleKind.QUESTION_PROFILE).map { it.validFrom to it.value })
        assertEquals(MonitoringProfiles.standard, after.of(ward, "Enfermaria Fictícia", "2026-12").profile)
        assertEquals(MonitoringProfiles.neonatal, after.of(ward, "Enfermaria Fictícia", "2027-01").profile)
    }
}
