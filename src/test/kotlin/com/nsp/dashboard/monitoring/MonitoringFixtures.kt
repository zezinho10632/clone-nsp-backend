package com.nsp.dashboard.monitoring

import com.nsp.dashboard.monitoring.domain.*
import tools.jackson.module.kotlin.jacksonObjectMapper
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import java.util.UUID

object MonitoringFixtures {
    /** Exercita a semente real do Flyway, sem uma segunda cópia das perguntas. */
    fun fields(): MonitoringFields {
        val sql = Files.readString(Path.of("src/main/resources/db/migration/V8__monitoring_schema_and_permissions.sql"))
        val json = sql.substringAfter("INSERT INTO monitoring_field_versions VALUES (1, '").substringBefore("'::jsonb);").replace("''", "'")
        return jacksonObjectMapper().readValue(json, MonitoringFields::class.java)
    }
    val user = MonitoringUser(UUID.randomUUID(), "Pessoa Fictícia", "pessoa@exemplo.test")
    val at: Instant = Instant.parse("2026-10-17T12:00:00Z")
    val sectorId: UUID = UUID.randomUUID()
    fun patient(answers: Map<String, Map<String, String>> = emptyMap()) = MonitoringEntryData("patient", "2026-10", sectorId, "Paciente Fictício Alfa", "FIC-17017", answers = answers)
    fun hygiene(moments: Map<String, String>, professional: String = "ENFERMEIRA(O)") = MonitoringEntryData("hygiene", "2026-10", sectorId, professional = professional, shift = "MATUTINO", adornment = "NÃO", technique = "TÉCNICA CORRETA", moments = moments)
}
