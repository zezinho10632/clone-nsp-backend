package com.nsp.dashboard.monitoring.domain

import com.nsp.dashboard.shared.domain.ValidationException
import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Dados fictícios. */
class MonitoringSectorRulesTest {
    private val unit = UUID.randomUUID()
    private val at = Instant.parse("2026-11-22T12:00:00Z")
    private fun rule(kind: MonitoringSectorRuleKind, value: String, from: String?, sector: UUID = unit) = MonitoringSectorRule(sector, kind, value, from, null, "Sistema", at)
    private val profile = MonitoringSectorRuleKind.QUESTION_PROFILE
    private val type = MonitoringSectorRuleKind.UNIT_TYPE

    @Test fun `vale a regra mais recente com inicio ate a competencia e os meses anteriores nao mudam`() {
        val rules = MonitoringSectorRules(listOf(rule(profile, MonitoringProfiles.neonatal, "2026-10"), rule(profile, MonitoringProfiles.standard, "2027-02")))
        assertEquals(MonitoringProfiles.standard, rules.of(unit, "Unidade Fictícia", "2026-09").profile)
        assertEquals(MonitoringProfiles.neonatal, rules.of(unit, "Unidade Fictícia", "2026-10").profile)
        assertEquals(MonitoringProfiles.neonatal, rules.of(unit, "Unidade Fictícia", "2027-01").profile)
        assertEquals(MonitoringProfiles.standard, rules.of(unit, "Unidade Fictícia", "2027-02").profile)
        assertNull(rules.inForce(unit, profile, "2026-09"))
    }

    @Test fun `regra desde sempre vale em qualquer mes ate outra comecar`() {
        val rules = MonitoringSectorRules(listOf(rule(type, MonitoringUnitTypes.ward, null), rule(type, MonitoringUnitTypes.intensiveCare, "2026-12")))
        assertFalse(rules.of(unit, "UTI Fictícia", "2020-01").intensiveCare)
        assertFalse(rules.of(unit, "UTI Fictícia", "2026-11").intensiveCare)
        assertTrue(rules.of(unit, "UTI Fictícia", "2026-12").intensiveCare)
        // Competência ainda desconhecida (leitura da planilha antes de achar o mês): só vale o que é desde sempre.
        assertFalse(rules.of(unit, "UTI Fictícia", "").intensiveCare)
    }

    @Test fun `sem regra o perfil e o padrao e o tipo vem sugerido pelo nome, marcado como nao definido`() {
        val suggested = MonitoringSectorRules.none.of(unit, "UTI Fictícia", "2026-11")
        assertEquals(MonitoringUnitRules(MonitoringProfiles.standard, intensiveCare = true, typeDefined = false), suggested)
        assertFalse(MonitoringSectorRules.none.of(unit, "Utilidades", "2026-11").intensiveCare)
        // Tipo definido vence o nome.
        val defined = MonitoringSectorRules(listOf(rule(type, MonitoringUnitTypes.ward, null))).of(unit, "UTI Fictícia", "2026-11")
        assertEquals(MonitoringUnitRules(MonitoringProfiles.standard, intensiveCare = false, typeDefined = true), defined)
    }

    @Test fun `regra de uma unidade nao vale para outra`() {
        val other = UUID.randomUUID()
        val rules = MonitoringSectorRules(listOf(rule(profile, MonitoringProfiles.neonatal, null, other)))
        assertEquals(MonitoringProfiles.standard, rules.of(unit, "Unidade Fictícia", "2026-11").profile)
        assertEquals(MonitoringProfiles.neonatal, rules.of(other, "Outra Fictícia", "2026-11").profile)
    }

    @Test fun `valor de outra regra e mes invalido sao recusados`() {
        assertFailsWith<ValidationException> { rule(profile, MonitoringUnitTypes.ward, null) }
        assertFailsWith<ValidationException> { rule(type, MonitoringProfiles.neonatal, null) }
        assertFailsWith<ValidationException> { rule(profile, MonitoringProfiles.neonatal, "2026-13") }
    }
}
