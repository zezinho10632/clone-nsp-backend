package com.nsp.dashboard.reporting.domain.policy

import kotlin.math.roundToInt

enum class AuditSourceState { PRESENT, ZERO, PERIOD_MISSING, TRUTH_SOURCE_MISSING, RECORD_MISSING }
enum class ConsistencyStatus { CONFORME, ATENCAO, CRITICO, PENDENTE, SEM_FONTE }
enum class ComparisonType(val label: String) {
    DESCRIPTION("Descrição"), CLASSIFICATION("Classificação"), PROFESSIONAL_CATEGORY("Categoria profissional")
}
data class AuditExpectation(val state: AuditSourceState, val value: Long?)
data class AuditComparison(val type: ComparisonType, val label: String, val state: AuditSourceState,
    val expected: Long?, val filled: Long?, val difference: Long?, val deficit: Long, val excess: Long,
    val coverage: Double?, val reconciled: Boolean, val situation: String)
data class AuditAssessment(val expected: AuditExpectation, val comparisons: List<AuditComparison>,
    val reconciledBases: Int, val divergentBases: Int, val deficit: Long, val excess: Long,
    val conformity: Int, val status: ConsistencyStatus)

class NotificationConsistencyPolicy {
    fun assess(periodExists: Boolean, expected: Long?, filled: Map<ComparisonType, Long?>): AuditAssessment {
        val source = when { !periodExists -> AuditSourceState.PERIOD_MISSING
            expected == null -> AuditSourceState.TRUTH_SOURCE_MISSING
            expected == 0L -> AuditSourceState.ZERO
            else -> AuditSourceState.PRESENT }
        val comparisons = ComparisonType.entries.map { type ->
            val value = filled[type]
            val state = when { source == AuditSourceState.PERIOD_MISSING || source == AuditSourceState.TRUTH_SOURCE_MISSING -> source
                value == null -> AuditSourceState.RECORD_MISSING
                value == 0L -> AuditSourceState.ZERO
                else -> AuditSourceState.PRESENT }
            val present = state == AuditSourceState.PRESENT || state == AuditSourceState.ZERO
            val difference = if (present) requireNotNull(value) - requireNotNull(expected) else null
            val deficit = difference?.let { maxOf(0L, -it) } ?: 0L
            val excess = difference?.let { maxOf(0L, it) } ?: 0L
            val situation = when (state) {
                AuditSourceState.PERIOD_MISSING -> "Período inexistente"
                AuditSourceState.TRUTH_SOURCE_MISSING -> "Fonte de verdade ausente"
                AuditSourceState.RECORD_MISSING -> "Registro inexistente"
                else -> when { deficit > 0 -> "Faltam $deficit"; excess > 0 -> "Sobram $excess"; else -> "Conforme" }
            }
            // não observado: cobertura de uma fonte zero é null (divisão indefinida).
            AuditComparison(type, type.label, state, expected, if (present) value else null, difference, deficit, excess,
                if (present && expected != 0L) value!!.toDouble() / expected!! * 100 else null, difference == 0L, situation)
        }
        val reconciled = comparisons.count { it.reconciled }
        val divergent = comparisons.count { it.difference != null && !it.reconciled }
        val deficit = comparisons.sumOf { it.deficit }; val excess = comparisons.sumOf { it.excess }
        val status = when { source == AuditSourceState.PERIOD_MISSING -> ConsistencyStatus.PENDENTE
            source == AuditSourceState.TRUTH_SOURCE_MISSING -> ConsistencyStatus.SEM_FONTE
            deficit > 0 -> ConsistencyStatus.CRITICO
            excess > 0 -> ConsistencyStatus.ATENCAO // não observado: excesso isolado sinaliza atenção.
            reconciled == 3 -> ConsistencyStatus.CONFORME
            else -> ConsistencyStatus.PENDENTE }
        return AuditAssessment(AuditExpectation(source, expected), comparisons, reconciled, divergent, deficit, excess,
            (reconciled / 3.0 * 100).roundToInt(), status)
    }
}
