package com.nsp.dashboard.reporting.domain

import com.nsp.dashboard.reporting.domain.policy.*
import org.junit.jupiter.api.Test
import kotlin.test.*

class ReportingDomainTest {
    private val consistency = NotificationConsistencyPolicy()
    @Test fun `preserva percentuais e ausencias sem derivar contagens`() {
        val values = linkedMapOf("stored" to 99.0, "missing" to null)
        assertEquals(values, IndicatorCalculationPolicy().recorded(values))
        assertEquals(mapOf("stored" to 49.5, "missing" to null), IndicatorCalculationPolicy().aggregate(listOf(values, mapOf("stored" to 0.0))))
        assertNull(IndicatorCalculationPolicy().aggregate(emptyList()))
    }
    @Test fun `lancamento todo zerado conta como sem dado, mas um zero isolado continua zero`() {
        val policy = IndicatorCalculationPolicy()
        assertEquals(mapOf("assessedOnAdmission" to null, "highRisk" to null, "lowRisk" to null),
            policy.recorded(linkedMapOf("assessedOnAdmission" to 0.0, "highRisk" to 0.0, "lowRisk" to null)))
        assertEquals(mapOf("assessedOnAdmission" to 0.0, "highRisk" to 12.5), policy.recorded(linkedMapOf("assessedOnAdmission" to 0.0, "highRisk" to 12.5)))
        val zeroed = policy.recorded(linkedMapOf("assessedOnAdmission" to 0.0))
        assertEquals(mapOf("assessedOnAdmission" to 96.0), policy.aggregate(listOf(zeroed, mapOf("assessedOnAdmission" to 96.0))))
        assertEquals(mapOf("assessedOnAdmission" to null), policy.aggregate(listOf(zeroed, zeroed)))
    }
    @Test fun `bases ausentes nao se tornam zeros conciliados`() {
        assertEquals(ConsistencyStatus.PENDENTE, consistency.assess(false, null, emptyMap()).status)
        assertEquals(ConsistencyStatus.SEM_FONTE, consistency.assess(true, null, emptyMap()).status)
        val zero = consistency.assess(true, 0, emptyMap())
        assertEquals(ConsistencyStatus.PENDENTE, zero.status)
        assertEquals(0, zero.divergentBases)
        assertEquals(AuditSourceState.RECORD_MISSING, zero.comparisons.first().state)
    }
    @Test fun `calcula diferencas deficits excessos cobertura e conformidade`() {
        val result = consistency.assess(true, 10, mapOf(ComparisonType.DESCRIPTION to 8, ComparisonType.CLASSIFICATION to 12, ComparisonType.PROFESSIONAL_CATEGORY to 10))
        assertEquals(ConsistencyStatus.CRITICO, result.status)
        assertEquals(2, result.divergentBases); assertEquals(33, result.conformity)
        assertEquals(2L, result.deficit); assertEquals(2L, result.excess)
        assertEquals(80.0, result.comparisons.first().coverage)
        assertEquals("Faltam 2", result.comparisons.first().situation)
        assertEquals("Sobram 2", result.comparisons[1].situation)
    }
    @Test fun `zero explicitamente registrado pode conciliar`() {
        val r = consistency.assess(true, 0, ComparisonType.entries.associateWith { 0L })
        assertEquals(ConsistencyStatus.CONFORME, r.status); assertEquals(100, r.conformity)
        assertTrue(r.comparisons.all { it.coverage == null && it.reconciled })
    }
    @Test fun `excesso isolado sinaliza atencao`() {
        assertEquals(ConsistencyStatus.ATENCAO, consistency.assess(true, 1, ComparisonType.entries.associateWith { 2L }).status)
    }
}
