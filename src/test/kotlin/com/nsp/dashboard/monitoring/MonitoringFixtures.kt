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
    /** A configuração depois da V24 (a semente da V8 + a pergunta nova). */
    fun fieldsWithPlaca(): MonitoringFields {
        val mapper = jacksonObjectMapper()
        val seed = fields()
        // V24 acrescenta a "Placa de identificação correta" à Meta 01, logo após a pulseira de alergia.
        val v24 = Files.readString(Path.of("src/main/resources/db/migration/V24__monitoring_placa_identificacao.sql"))
        val placa = mapper.readValue(v24.substringAfter("question constant jsonb := '").substringBefore("';"), MonitoringQuestion::class.java)
        val meta01 = seed.metas.getValue("01").flatMap { if (it.key == "pulseira_alergia") listOf(it, placa) else listOf(it) }
        return seed.copy(version = seed.version + 1, metas = seed.metas + ("01" to meta01))
    }
    val user = MonitoringUser(UUID.randomUUID(), "Pessoa Fictícia", "pessoa@exemplo.test")
    val at: Instant = Instant.parse("2026-10-17T12:00:00Z")
    val sectorId: UUID = UUID.randomUUID()
    fun patient(answers: Map<String, Map<String, String>> = emptyMap()) = MonitoringEntryData("patient", "2026-10", sectorId, "Paciente Fictício Alfa", "FIC-17017", answers = answers)
    fun hygiene(moments: Map<String, String>, professional: String = "ENFERMEIRA(O)") = MonitoringEntryData("hygiene", "2026-10", sectorId, professional = professional, shift = "MATUTINO", adornment = "NÃO", technique = "TÉCNICA CORRETA", moments = moments)
}
