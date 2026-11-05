package com.nsp.dashboard.indicators.adapter.rest.request

import jakarta.validation.constraints.*

data class UpdateFallRiskAssessmentRequest(
    @field:DecimalMin("0", message = "deve ser maior ou igual a 0")
    @field:DecimalMax("100", message = "deve ser menor ou igual a 100")
    val assessedOnAdmission: Double? = null,
    @field:DecimalMin("0", message = "deve ser maior ou igual a 0")
    @field:DecimalMax("100", message = "deve ser menor ou igual a 100")
    val highRisk: Double? = null,
    @field:DecimalMin("0", message = "deve ser maior ou igual a 0")
    @field:DecimalMax("100", message = "deve ser menor ou igual a 100")
    val mediumRisk: Double? = null,
    @field:DecimalMin("0", message = "deve ser maior ou igual a 0")
    @field:DecimalMax("100", message = "deve ser menor ou igual a 100")
    val lowRisk: Double? = null,
    val baseUpdatedAt: java.time.Instant? = null,
)
