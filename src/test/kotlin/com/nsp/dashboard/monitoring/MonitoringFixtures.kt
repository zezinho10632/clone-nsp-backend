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
    /** A configuração depois da V26: o padrão da V24 + o perfil neonatal, montado com as perguntas literais da própria V26. */
    fun fieldsWithNeonatal(): MonitoringFields {
        val mapper = jacksonObjectMapper()
        val base = fieldsWithPlaca()
        val v26 = Files.readString(Path.of("src/main/resources/db/migration/V26__monitoring_neonatal_profile.sql"))
        fun literal(marker: String) = mapper.readValue(v26.substringAfter(marker).substringAfter("'").substringBefore("]'") + "]", Array<MonitoringQuestion>::class.java).toList()
        val new02 = literal("new02 jsonb := ")
        val rest02 = base.metas.getValue("02").filter { old -> new02.none { it.key == old.key } }.map { it.copy(active = false) }
        val new06 = base.metas.getValue("06").map {
            when (it.key) {
                "mews_adm" -> it.copy(text = "Escala de PEWS na admissão")
                "mews_dia" -> it.copy(text = "Escala de PEWS diária")
                else -> it
            }
        }
        return base.copy(version = base.version + 1, neonatal = base.metas + ("02" to new02 + rest02) + ("06" to new06) + ("71" to literal("new71 constant jsonb := ")))
    }
    val user = MonitoringUser(UUID.randomUUID(), "Pessoa Fictícia", "pessoa@exemplo.test")
    val at: Instant = Instant.parse("2026-10-17T12:00:00Z")
    val sectorId: UUID = UUID.randomUUID()
    fun patient(answers: Map<String, Map<String, String>> = emptyMap()) = MonitoringEntryData("patient", "2026-10", sectorId, "Paciente Fictício Alfa", "FIC-17017", answers = answers)
    fun hygiene(moments: Map<String, String>, professional: String = "ENFERMEIRA(O)") = MonitoringEntryData("hygiene", "2026-10", sectorId, professional = professional, shift = "MATUTINO", adornment = "NÃO", technique = "TÉCNICA CORRETA", moments = moments)
}
