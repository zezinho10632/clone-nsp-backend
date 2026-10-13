package com.nsp.dashboard.indicators.adapter.rest.request

import jakarta.validation.Valid
import jakarta.validation.constraints.*
import java.util.UUID

data class CreatePressureInjuryRiskAssessmentRequest(
    val periodId: UUID,
    val sectorId: UUID,
    @field:DecimalMin("0", message = "deve ser maior ou igual a 0")
    @field:DecimalMax("100", message = "deve ser menor ou igual a 100")
    val assessedOnAdmission: Double,
    @field:DecimalMin("0", message = "deve ser maior ou igual a 0")
    @field:DecimalMax("100", message = "deve ser menor ou igual a 100")
    val veryHigh: Double,
    @field:DecimalMin("0", message = "deve ser maior ou igual a 0")
    @field:DecimalMax("100", message = "deve ser menor ou igual a 100")
    val highRisk: Double,
    @field:DecimalMin("0", message = "deve ser maior ou igual a 0")
    @field:DecimalMax("100", message = "deve ser menor ou igual a 100")
    val mediumRisk: Double,
    @field:DecimalMin("0", message = "deve ser maior ou igual a 0")
    @field:DecimalMax("100", message = "deve ser menor ou igual a 100")
    val lowRisk: Double,
    @field:DecimalMin("0", message = "deve ser maior ou igual a 0")
    @field:DecimalMax("100", message = "deve ser menor ou igual a 100")
    val moderateRisk: Double,
    @field:DecimalMin("0", message = "deve ser maior ou igual a 0")
    @field:DecimalMax("100", message = "deve ser menor ou igual a 100")
    val notAssessed: Double,
)

data class PressureInjuryRiskAssessmentBatchRequest(@field:Valid @field:NotEmpty val items: List<CreatePressureInjuryRiskAssessmentRequest>)
