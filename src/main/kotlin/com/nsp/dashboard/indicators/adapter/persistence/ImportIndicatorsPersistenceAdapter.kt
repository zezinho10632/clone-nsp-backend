package com.nsp.dashboard.indicators.adapter.persistence

import com.nsp.dashboard.indicators.usecase.port.ImportIndicatorsPort
import com.nsp.dashboard.shared.persistence.ImmutableImportWriter
import org.springframework.context.annotation.Profile
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Component

@Component
@Profile("migration & !dev & !test")
class ImportIndicatorsPersistenceAdapter(jdbc: NamedParameterJdbcTemplate) : ImportIndicatorsPort {
    private val writer = ImmutableImportWriter(jdbc)
    private val tables = mapOf(
        "compliance_indicators" to "id period_id sector_id complete_wristband patient_communication medication_identified hand_hygiene_adherence fall_risk_assessment pressure_injury_risk_assessment fall_risk_assessment_admission pressure_injury_risk_assessment_admission created_by created_at updated_at".split(" ").toSet(),
        "fall_risk_assessments" to "id period_id sector_id assessed_on_admission high_risk medium_risk low_risk created_by created_at updated_at".split(" ").toSet(),
        "pressure_injury_risk_assessments" to "id period_id sector_id assessed_on_admission very_high high_risk medium_risk low_risk moderate_risk not_assessed created_by created_at updated_at".split(" ").toSet()
    )
    override fun importRecord(table: String, values: Map<String, Any?>) =
        writer.insert(table, requireNotNull(tables[table]) { "Tabela não pertence a indicators: $table" }, values)
}
