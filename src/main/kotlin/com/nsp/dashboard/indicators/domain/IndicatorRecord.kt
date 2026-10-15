package com.nsp.dashboard.indicators.domain

import com.nsp.dashboard.shared.domain.DomainException
import java.time.Instant
import java.util.UUID

interface IndicatorRecord {
    val id: UUID
    val periodId: UUID
    val sectorId: UUID
    val createdBy: UUID?
    val createdAt: Instant?
    val updatedAt: Instant?
    fun values(): Map<String, Double?>
    fun overwrite(values: Map<String, Double?>, now: Instant): IndicatorRecord
}

class IndicatorValidationException(field: String, message: String) : DomainException(
    "VALIDATION_ERROR", "Erro de validação", mapOf("fields" to listOf(mapOf("field" to field, "message" to message))),
)

object IndicatorPercentages {
    /** `requireAll = false`: lançamento individual de conformidade, em que o app original envia vazio o que não foi preenchido. */
    fun validateLaunch(kind: IndicatorKind, values: Map<String, Double?>, requireAll: Boolean = true) {
        val required = when (kind) {
            IndicatorKind.COMPLIANCE -> listOf("completeWristband", "patientCommunication", "medicationIdentified", "handHygieneAdherence", "fallRiskAssessment", "pressureInjuryRiskAssessment")
            IndicatorKind.FALL_RISK -> listOf("assessedOnAdmission", "highRisk", "mediumRisk", "lowRisk")
            IndicatorKind.PRESSURE_INJURY -> listOf("assessedOnAdmission", "veryHigh", "highRisk", "mediumRisk", "lowRisk", "moderateRisk", "notAssessed")
        }
        if (requireAll) required.forEach { if (values[it] == null) throw IndicatorValidationException(it, "não deve ser nulo") }
        validate(values)
    }
    fun validate(values: Map<String, Double?>) {
        values.forEach { (field, value) ->
            if (value != null) {
                if (!value.isFinite() || value > 100) throw IndicatorValidationException(field, "deve ser menor ou igual a 100")
                if (value < 0) throw IndicatorValidationException(field, "deve ser maior ou igual a 0")
            }
        }
    }
}

// não observado: texto do conflito segue o padrão dos cadastros; shape é observado.
class DuplicateIndicatorException(val conflictingResource: IndicatorRecord) : RuntimeException("Recurso já existe")
