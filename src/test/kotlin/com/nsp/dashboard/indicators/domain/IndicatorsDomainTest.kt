package com.nsp.dashboard.indicators.domain

import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.UUID
import kotlin.test.*

class IndicatorsDomainTest {
    private val fields = listOf(
        listOf("completeWristband", "patientCommunication", "medicationIdentified", "handHygieneAdherence", "fallRiskAssessment", "pressureInjuryRiskAssessment", "fallRiskAssessmentAdmission", "pressureInjuryRiskAssessmentAdmission"),
        listOf("assessedOnAdmission", "highRisk", "mediumRisk", "lowRisk"),
        listOf("assessedOnAdmission", "veryHigh", "highRisk", "mediumRisk", "lowRisk", "moderateRisk", "notAssessed"),
    )
    private val now = Instant.parse("2030-01-01T00:00:00.123456789Z")
    @Test fun `todos os dezenove campos rejeitam negativo acima de cem e nao finitos`() {
        for ((i, kind) in IndicatorKind.entries.withIndex()) for (field in fields[i]) for (bad in listOf(-0.01, 100.01, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)) {
            val ex = assertFailsWith<IndicatorValidationException> {
                IndicatorRecords.create(kind, UUID.randomUUID(), UUID.randomUUID(), fields[i].associateWith { 50.0 } + (field to bad), null, now)
            }
            assertEquals("VALIDATION_ERROR", ex.code)
            assertEquals(field, (((ex.details as Map<*, *>)["fields"] as List<*>).single() as Map<*, *>)["field"])
        }
    }
    @Test fun `limites zero e cem permitidos sem alterar fracoes nem somas`() {
        for ((i, kind) in IndicatorKind.entries.withIndex()) for (value in listOf(0.0, 100.0, 12.3456789)) {
            val values = fields[i].associateWith { value }
            val r = IndicatorRecords.create(kind, UUID.randomUUID(), UUID.randomUUID(), values, null, now)
            assertEquals(values, r.values()); assertEquals(4, r.id.version())
            assertEquals(Instant.parse("2030-01-01T00:00:00.123456Z"), r.createdAt)
        }
    }
    @Test fun `sobrescrita preserva id periodo setor autor e criacao`() {
        val author = UUID.randomUUID()
        for ((i, kind) in IndicatorKind.entries.withIndex()) {
            val r = IndicatorRecords.create(kind, UUID.randomUUID(), UUID.randomUUID(), fields[i].associateWith { 11.1111 }, author, now)
            val updated = r.overwrite(fields[i].associateWith { 22.2222 }, now.plusSeconds(10))
            assertEquals(r.id, updated.id); assertEquals(r.periodId, updated.periodId); assertEquals(r.sectorId, updated.sectorId)
            assertEquals(author, updated.createdBy); assertEquals(r.createdAt, updated.createdAt); assertNotEquals(r.updatedAt, updated.updatedAt)
            assertTrue(updated.values().values.all { it == 22.2222 }); assertTrue(r.values().values.all { it == 11.1111 })
        }
    }
    @Test fun `admissoes historicas permanecem nulas`() {
        val values = fields[0].filterNot { it.endsWith("Admission") }.associateWith { 75.0 }
        val r = IndicatorRecords.create(IndicatorKind.COMPLIANCE, UUID.randomUUID(), UUID.randomUUID(), values, null, now)
        assertNull(r.values()["fallRiskAssessmentAdmission"]); assertNull(r.values()["pressureInjuryRiskAssessmentAdmission"])
        assertNull(r.createdBy)
    }
    @Test fun `sobrescrita invalida nao altera original`() {
        val r = IndicatorRecords.create(IndicatorKind.FALL_RISK, UUID.randomUUID(), UUID.randomUUID(), fields[1].associateWith { 50.0 }, null, now)
        assertFailsWith<IndicatorValidationException> { r.overwrite(r.values() + ("lowRisk" to 101.0), now) }
        assertEquals(50.0, r.values()["lowRisk"])
    }
    @Test fun `restaurar historico preserva percentuais ausentes sem fabricar zero`() {
        for (kind in IndicatorKind.entries) {
            val r = IndicatorRecords.restore(kind, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), emptyMap(), null, now, now)
            assertTrue(r.values().values.all { it == null })
            assertEquals(now, r.createdAt); assertNull(r.createdBy)
        }
    }
    @Test fun `novos lancamentos exigem cada percentual basico inclusive via API publica`() {
        for ((i, kind) in IndicatorKind.entries.withIndex()) for (field in fields[i].filterNot { kind == IndicatorKind.COMPLIANCE && it.endsWith("Admission") }) {
            val ex = assertFailsWith<IndicatorValidationException> {
                IndicatorRecords.create(kind, UUID.randomUUID(), UUID.randomUUID(), fields[i].associateWith { 50.0 }.filterKeys { it != field }, null, now)
            }
            assertEquals("VALIDATION_ERROR", ex.code)
        }
    }

}
