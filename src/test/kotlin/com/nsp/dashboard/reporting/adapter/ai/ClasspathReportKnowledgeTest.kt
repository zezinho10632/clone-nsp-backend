package com.nsp.dashboard.reporting.adapter.ai

import org.junit.jupiter.api.Test
import kotlin.test.*

class ClasspathReportKnowledgeTest {
    private val knowledge = ClasspathReportKnowledge()
    @Test fun `retorna somente chaves solicitadas e situacao sempre`() {
        val excerpts = knowledge.excerptsFor(setOf("completeWristband", "handHygieneAdherence", "desconhecida"))
        assertEquals(3, excerpts.size)
        assertTrue(excerpts.any { it.startsWith("## completeWristband") })
        assertTrue(excerpts.any { it.startsWith("## handHygieneAdherence") })
        assertTrue(excerpts.last().startsWith("## situacao"))
        assertFalse(excerpts.any { it.contains("## medicationIdentified") })
        assertTrue(excerpts.last().contains("0,5"))
    }
    @Test fun `ausencia de indicadores ainda inclui situacao e nao duplica`() {
        assertEquals(1, knowledge.excerptsFor(emptySet()).size)
        assertEquals(1, knowledge.excerptsFor(setOf("situacao")).size)
    }
    @Test fun `acervo contem os oito indicadores`() {
        val keys = setOf("completeWristband", "patientCommunication", "medicationIdentified", "handHygieneAdherence",
            "fallRiskAssessmentAdmission", "fallRiskAssessment", "pressureInjuryRiskAssessmentAdmission", "pressureInjuryRiskAssessment")
        assertEquals(9, knowledge.excerptsFor(keys).size)
    }
}
