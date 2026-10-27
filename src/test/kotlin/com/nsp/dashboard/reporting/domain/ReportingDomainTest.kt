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
    @Test fun `nivel de risco em branco conta como zero e o geral volta a somar 100`() {
        val policy = IndicatorCalculationPolicy()
        val kind = com.nsp.dashboard.indicators.domain.IndicatorKind.FALL_RISK
        // Unidade A preencheu os três níveis; a B deixou "médio" em branco. Antes o médio do Geral era 50 (só A): 125%.
        val a = policy.riskLevels(kind, linkedMapOf("assessedOnAdmission" to 90.0, "highRisk" to 25.0, "mediumRisk" to 50.0, "lowRisk" to 25.0))
        val b = policy.riskLevels(kind, linkedMapOf("assessedOnAdmission" to null, "highRisk" to 50.0, "mediumRisk" to null, "lowRisk" to 50.0))
        assertEquals(mapOf("assessedOnAdmission" to null, "highRisk" to 50.0, "mediumRisk" to 0.0, "lowRisk" to 50.0), b)
        val general = policy.aggregate(listOf(a, b))!!
        assertEquals(100.0, listOf("highRisk", "mediumRisk", "lowRisk").sumOf { general[it]!! })
        assertEquals(90.0, general["assessedOnAdmission"])
        // Sem nenhum nível preenchido continua sem dado.
        val empty = linkedMapOf<String, Double?>("assessedOnAdmission" to 80.0, "highRisk" to null, "mediumRisk" to null, "lowRisk" to null)
        assertEquals(empty, policy.riskLevels(kind, empty))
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
