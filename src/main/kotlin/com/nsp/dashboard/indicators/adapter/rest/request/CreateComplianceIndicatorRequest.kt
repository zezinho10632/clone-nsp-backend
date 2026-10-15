package com.nsp.dashboard.indicators.adapter.rest.request

import jakarta.validation.Valid
import jakarta.validation.constraints.*
import java.util.UUID

data class CreateComplianceIndicatorRequest(
    val periodId: UUID,
    val sectorId: UUID,
    @field:DecimalMin("0", message = "deve ser maior ou igual a 0")
    @field:DecimalMax("100", message = "deve ser menor ou igual a 100")
    val completeWristband: Double? = null,
    @field:DecimalMin("0", message = "deve ser maior ou igual a 0")
    @field:DecimalMax("100", message = "deve ser menor ou igual a 100")
    val patientCommunication: Double? = null,
    @field:DecimalMin("0", message = "deve ser maior ou igual a 0")
    @field:DecimalMax("100", message = "deve ser menor ou igual a 100")
    val medicationIdentified: Double? = null,
    @field:DecimalMin("0", message = "deve ser maior ou igual a 0")
    @field:DecimalMax("100", message = "deve ser menor ou igual a 100")
    val handHygieneAdherence: Double? = null,
    @field:DecimalMin("0", message = "deve ser maior ou igual a 0")
    @field:DecimalMax("100", message = "deve ser menor ou igual a 100")
    val fallRiskAssessment: Double? = null,
    @field:DecimalMin("0", message = "deve ser maior ou igual a 0")
    @field:DecimalMax("100", message = "deve ser menor ou igual a 100")
    val pressureInjuryRiskAssessment: Double? = null,
    @field:DecimalMin("0", message = "deve ser maior ou igual a 0")
    @field:DecimalMax("100", message = "deve ser menor ou igual a 100")
    val fallRiskAssessmentAdmission: Double? = null,
    @field:DecimalMin("0", message = "deve ser maior ou igual a 0")
    @field:DecimalMax("100", message = "deve ser menor ou igual a 100")
    val pressureInjuryRiskAssessmentAdmission: Double? = null,
)

data class ComplianceIndicatorBatchRequest(@field:Valid @field:NotEmpty val items: List<CreateComplianceIndicatorRequest>)
