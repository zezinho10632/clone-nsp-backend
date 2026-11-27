package com.nsp.dashboard.monitoring.adapter.rest.request

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import tools.jackson.databind.annotation.JsonDeserialize
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** As chaves de meta são 01, 02, 03, 05, 06 e 07. Respostas vazias podem ser omitidas. */
@JsonIgnoreProperties(value = ["id", "createdBy", "createdAt", "updatedBy", "updatedAt", "deleted", "fieldsVersion"])
data class SaveMonitoringEntryRequest(
    val kind: String, val competence: String, val sectorId: UUID,
    val name: String? = null, val record: String? = null, val bed: String? = null,
    val admissionDate: LocalDate? = null, val monitoringDate: LocalDate? = null,
    val answers: Map<String, Map<String, String>> = emptyMap(), val notApplicable: Map<String, Boolean> = emptyMap(),
    val professional: String? = null, val shift: String? = null, val adornment: String? = null,
    val moments: Map<String, String> = emptyMap(), val technique: String? = null, val reason: String? = null,
    /** `updatedAt` do registro quando o aparelho o copiou; diferente do atual dá 409 RECORD_CHANGED. Omitido: sem conferência. */
    val baseUpdatedAt: Instant? = null,
    /** `true` quando o envio saiu da fila do aparelho (feito sem internet); omitido/false = envio direto. */
    val offline: Boolean? = null,
    /** Horário em que o lançamento foi feito no aparelho (só vale com `offline`). */
    val deviceAt: Instant? = null,
)
data class SendMonitoringUnitRequest(val competence: String, val sectorId: UUID)
data class SaveMonitoringDistributionRequest(val competence: String, val sectorId: UUID, val collaboratorId: UUID, @field:JsonDeserialize(contentUsing = MonitoringQuotaDeserializer::class) val quotas: Map<String, Int>? = null, val extra: Set<UUID> = emptySet(), val replaceExisting: Boolean = false, val hygieneResponsible: UUID? = null)
/** `questionKey` nulo desfaz a escolha ("usar o % da meta"). */
data class SaveMonitoringIndicatorChoiceRequest(val competence: String, val sectorId: UUID, val meta: String, val questionKey: String? = null)
data class CopyMonitoringDistributionRequest(val competence: String)
data class MonitoringQuestionRequest(
    val key: String = "", val text: String, val type: String, val percentage: Boolean = false,
    val options: List<String> = emptyList(), val active: Boolean = true, val optional: Boolean = false,
    val group: String? = null, val `when`: List<String>? = null, val locked: Boolean = false,
)
@JsonIgnoreProperties(value = ["updatedBy", "updatedAt", "changes", "neonatal"])
data class SaveMonitoringFieldsRequest(val version: Long, val metas: Map<String, List<MonitoringQuestionRequest>>, /** `standard` (padrão) ou `neonatal`: qual perfil `metas` substitui. */ val profile: String = "standard")
/** `validFrom` = "AAAA-MM"; nulo (desde sempre) só na primeira definição da regra na unidade. */
data class SetMonitoringSectorRuleRequest(val value: String, val validFrom: String? = null)
