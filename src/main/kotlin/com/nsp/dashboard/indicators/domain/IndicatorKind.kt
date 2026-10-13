package com.nsp.dashboard.indicators.domain

enum class IndicatorKind(val resource: String, val auditLabel: String) {
    COMPLIANCE("ComplianceIndicator", "compliance"),
    FALL_RISK("FallRiskAssessment", "risco de queda"),
    PRESSURE_INJURY("PressureInjuryRiskAssessment", "risco de lesão");
}
