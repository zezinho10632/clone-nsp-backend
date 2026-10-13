package com.nsp.dashboard.indicators.domain

import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID

data class FallRiskAssessment(
    override val id: UUID,
    override val periodId: UUID,
    override val sectorId: UUID,
    val assessedOnAdmission: Double?,
    val highRisk: Double?,
    val mediumRisk: Double?,
    val lowRisk: Double?,
    override val createdBy: UUID?,
    override val createdAt: Instant?,
    override val updatedAt: Instant?,
) : IndicatorRecord {
    init { IndicatorPercentages.validate(values()) }
    override fun values(): Map<String, Double?> = linkedMapOf("assessedOnAdmission" to assessedOnAdmission, "highRisk" to highRisk, "mediumRisk" to mediumRisk, "lowRisk" to lowRisk)
    override fun overwrite(values: Map<String, Double?>, now: Instant) = copy(
        assessedOnAdmission = values["assessedOnAdmission"],
        highRisk = values["highRisk"],
        mediumRisk = values["mediumRisk"],
        lowRisk = values["lowRisk"],
        updatedAt = now.truncatedTo(ChronoUnit.MICROS),
    )
}
