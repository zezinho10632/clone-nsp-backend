package com.nsp.dashboard.indicators.adapter.rest.request

import jakarta.validation.constraints.*

data class UpdateComplianceIndicatorRequest(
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
    val baseUpdatedAt: java.time.Instant? = null,
) {
    @get:com.fasterxml.jackson.annotation.JsonIgnore
    val suppliedAdmissions = mutableSetOf<String>()

    @field:DecimalMin("0", message = "deve ser maior ou igual a 0")
    @field:DecimalMax("100", message = "deve ser menor ou igual a 100")
    var fallRiskAssessmentAdmission: Double? = null
        set(value) { field = value; suppliedAdmissions.add("fallRiskAssessmentAdmission") }

    @field:DecimalMin("0", message = "deve ser maior ou igual a 0")
    @field:DecimalMax("100", message = "deve ser menor ou igual a 100")
    var pressureInjuryRiskAssessmentAdmission: Double? = null
        set(value) { field = value; suppliedAdmissions.add("pressureInjuryRiskAssessmentAdmission") }
}
