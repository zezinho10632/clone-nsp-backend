package com.nsp.dashboard.indicators.domain

import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID

data class PressureInjuryRiskAssessment(
    override val id: UUID,
    override val periodId: UUID,
    override val sectorId: UUID,
    val assessedOnAdmission: Double?,
    val veryHigh: Double?,
    val highRisk: Double?,
    val mediumRisk: Double?,
    val lowRisk: Double?,
    val moderateRisk: Double?,
    val notAssessed: Double?,
    override val createdBy: UUID?,
    override val createdAt: Instant?,
    override val updatedAt: Instant?,
) : IndicatorRecord {
    init { IndicatorPercentages.validate(values()) }
    override fun values(): Map<String, Double?> = linkedMapOf("assessedOnAdmission" to assessedOnAdmission, "veryHigh" to veryHigh, "highRisk" to highRisk, "mediumRisk" to mediumRisk, "lowRisk" to lowRisk, "moderateRisk" to moderateRisk, "notAssessed" to notAssessed)
    override fun overwrite(values: Map<String, Double?>, now: Instant) = copy(
        assessedOnAdmission = values["assessedOnAdmission"],
        veryHigh = values["veryHigh"],
        highRisk = values["highRisk"],
        mediumRisk = values["mediumRisk"],
        lowRisk = values["lowRisk"],
        moderateRisk = values["moderateRisk"],
        notAssessed = values["notAssessed"],
        updatedAt = now.truncatedTo(ChronoUnit.MICROS),
    )
}
