package com.nsp.dashboard.monitoring.domain

import com.nsp.dashboard.monitoring.MonitoringFixtures as F
import com.nsp.dashboard.shared.domain.ValidationException
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.util.UUID
import kotlin.test.*

class MonitoringDomainTest {
    private val fields = F.fields()
    private fun question(meta: String, key: String, values: List<String>) = MonitoringCalculations.calculate(values.map { F.patient(mapOf(meta to mapOf(key to it))) }, fields).metas.getValue(meta).questions.single { it.key == key }
    @Test fun `metas de qualidade usam oitenta e noventa e cinco e dez pontos de proximidade`() {
        assertEquals("ok", MonitoringCalculations.qualityStatus(80.0))
        assertEquals("perto", MonitoringCalculations.qualityStatus(70.0))
        assertEquals("longe", MonitoringCalculations.qualityStatus(69.9))
        assertEquals("perto", MonitoringCalculations.qualityStatus(85.0, MonitoringCalculations.admissionTarget))
        assertEquals("ok", MonitoringCalculations.qualityStatus(95.0, MonitoringCalculations.admissionTarget))
        assertNull(MonitoringCalculations.qualityStatus(null))
    }
    @Test fun `CA3 sim nao e nao se aplica com uma casa decimal`() {
        val q = question("01", "pulseira", List(10) { "SIM" } + List(5) { "NÃO" })
        assertEquals(15, q.valid); assertEquals(66.7, q.percent)
        val na = question("01", "pulseira", List(14) { "SIM" } + "NÃO SE APLICA")
        assertEquals(100.0, na.percent); assertEquals(1, na.notApplicable)
        assertNull(question("01", "pulseira", listOf("NÃO SE APLICA")).percent)
    }
    @Test fun `CA4 R12 media por pergunta com denominadores diferentes`() {
        val entries = listOf(F.patient(mapOf("01" to mapOf("pulseira" to "SIM", "pulseira_correta" to "NÃO"))), F.patient(mapOf("01" to mapOf("pulseira" to "SIM"))), F.patient(mapOf("01" to mapOf("pulseira" to "NÃO"))))
        assertEquals(33.3, MonitoringCalculations.calculate(entries, fields).metas.getValue("01").percent)
    }
    @Test fun `CA5 higiene conta oportunidades e agrupa categorias e momentos`() {
        val entries = (0..3).map { i -> F.hygiene(MonitoringMetas.moments.associateWith { if (i < 2) MonitoringMetas.actions[0] else MonitoringMetas.actions[2] }) }
        assertEquals(20, MonitoringCalculations.calculate(entries, fields).hygiene.total.observed)
        assertEquals(50.0, MonitoringCalculations.calculate(entries, fields).hygiene.total.percent)
        val categories = listOf(
            F.hygiene(MonitoringMetas.moments.associateWith { MonitoringMetas.actions[0] }), F.hygiene(MonitoringMetas.moments.associateWith { MonitoringMetas.actions[2] }),
            F.hygiene(MonitoringMetas.moments.mapIndexed { i, m -> m to if (i == 0) MonitoringMetas.actions[1] else MonitoringMetas.actions[2] }.toMap(), "FISIOTERAPEUTA"),
            F.hygiene(MonitoringMetas.moments.associateWith { MonitoringMetas.actions[2] }, "FISIOTERAPEUTA"))
        val h = MonitoringCalculations.calculate(categories, fields).hygiene
        assertEquals(50.0, h.byProfessional.getValue("ENFERMEIRA(O)").percent)
        assertEquals(10.0, h.byProfessional.getValue("FISIOTERAPEUTA").percent)
        assertEquals(50.0, h.byMoment.getValue("antes_contato").percent)
        assertNull(h.byProfessional.getValue("OUTROS").percent)
    }
    @Test fun `paciente gravado com todas metas em branco conclui e conta sem mudar percentual`() {
        val data = F.patient()
        data.validate(fields)
        val progress = MonitoringCalculations.progress(listOf(data), fields, MonitoringMetas.defaultQuotas, "UTI GERAL 1", "2026-10")
        assertEquals(5, progress.done)
        for (meta in MonitoringMetas.patient) {
            assertTrue(data.metaDone(meta, fields))
            assertEquals(1, progress.metas.getValue(meta).done)
            assertNull(MonitoringCalculations.calculate(listOf(data), fields).metas.getValue(meta).percent)
            val na = data.copy(notApplicable = mapOf(meta to true))
            assertFalse(na.metaDone(meta, fields))
            assertEquals(0, MonitoringCalculations.progress(listOf(na), fields, MonitoringMetas.defaultQuotas, "UTI GERAL 1", "2026-10").metas.getValue(meta).done)
        }
        assertFalse(F.hygiene(emptyMap()).metaDone("01", fields))
        val answered = F.patient(mapOf("01" to mapOf("pulseira" to "SIM", "pulseira_correta" to "NÃO")))
        assertEquals(50.0, MonitoringCalculations.calculate(listOf(data, answered), fields).metas.getValue("01").percent)
    }
    @Test fun `rotulo so entra no percentual com infusao sim mas nao impede conclusao`() {
        val no = F.patient(mapOf("03" to mapOf("identificadas" to "SIM", "aprazamento" to "SIM", "alergia_pront" to "SIM", "infusao" to "NÃO", "r_nome" to "NÃO")))
        assertTrue(no.metaDone("03", fields))
        assertEquals(100.0, MonitoringCalculations.calculate(listOf(no), fields).metas.getValue("03").percent)
        val yes = no.copy(answers = mapOf("03" to (no.answers.getValue("03") + ("infusao" to "SIM"))))
        assertTrue(yes.metaDone("03", fields))
        assertEquals(75.0, MonitoringCalculations.calculate(listOf(yes), fields).metas.getValue("03").percent)
        val blankLabel = yes.copy(answers = mapOf("03" to yes.answers.getValue("03").minus("r_nome")))
        assertTrue(blankLabel.metaDone("03", fields))
        assertEquals(100.0, MonitoringCalculations.calculate(listOf(blankLabel), fields).metas.getValue("03").percent)
        for (infusion in listOf("NÃO", "")) {
            val data = blankLabel.copy(answers = mapOf("03" to (blankLabel.answers.getValue("03") + ("infusao" to infusion))))
            assertTrue(data.metaDone("03", fields))
        }
    }
    @Test fun `03 novembro paciente lancado conclui metas mesmo com principais em branco`() {
        val required = mapOf(
            "01" to listOf("pulseira", "pulseira_correta", "pulseira_queda", "pulseira_alergia"),
            "02" to listOf("apresentam", "boletim", "bioimagem", "mudanca"),
            "03" to listOf("identificadas", "aprazamento", "alergia_pront"),
            "06" to listOf("mews_dia", "escala_adm", "diaria", "orientacao", "folder"),
            "07" to listOf("risco_adm", "diaria", "orientacao", "cartilha"),
        )
        for ((meta, keys) in required) {
            val answers = keys.associateWith { key -> fields.metas.getValue(meta).single { it.key == key }.let { if (it.type == "list") it.options.first() else "SIM" } }
            val data = F.patient(mapOf(meta to answers))
            assertTrue(data.metaDone(meta, fields), meta)
            assertEquals(1, MonitoringCalculations.progress(listOf(data), fields, MonitoringMetas.defaultQuotas, "UTI GERAL 1", "2026-10").metas.getValue(meta).done)
            assertFalse(data.copy(notApplicable = mapOf(meta to true)).metaDone(meta, fields))
            for (q in fields.metas.getValue(meta)) {
                for (blank in listOf("", "   ")) {
                    val missing = data.copy(answers = mapOf(meta to (answers + (q.key to blank))))
                    assertTrue(missing.metaDone(meta, fields), "$meta.${q.key}: lançado substitui exigência de principais")
                }
            }
        }
    }
    @Test fun `principais desativadas opcionais ou condicionais nao impedem conclusao`() {
        val original = fields.metas.getValue("01").first()
        val answers = fields.metas.getValue("01").filter { it.key != original.key }.associate { it.key to "SIM" }
        val data = F.patient(mapOf("01" to answers))
        for (changed in listOf(original.copy(active = false), original.copy(optional = true), original.copy(`when` = listOf("pulseira_correta", "SIM")), original.copy(percentage = false))) {
            val config = fields.copy(metas = fields.metas + ("01" to fields.metas.getValue("01").map { if (it.key == original.key) changed else it }))
            assertTrue(data.metaDone("01", config))
        }
    }
    @Test fun `nao se aplica ao paciente exclui apenas aquela meta e nunca completa`() {
        val data = F.patient(mapOf("01" to mapOf("pulseira" to "NÃO"), "02" to mapOf("boletim" to "SIM"))).copy(notApplicable = mapOf("01" to true))
        val c = MonitoringCalculations.calculate(listOf(data), fields)
        assertNull(c.metas.getValue("01").percent); assertEquals(100.0, c.metas.getValue("02").percent)
        assertFalse(data.metaDone("01", fields))
    }
    @Test fun `progresso limita total exigido permite quantidade zero e nao exige envio completo`() {
        val hygiene = F.hygiene(mapOf("antes_contato" to MonitoringMetas.actions[0]))
        assertTrue(hygiene.hygieneDone("UTI GERAL 1")); assertFalse(hygiene.copy(moments = emptyMap()).hygieneDone("UTI GERAL 1"))
        val quotas = MonitoringMetas.all.associateWith { if (it == "05") 1 else 0 }
        val progress = MonitoringCalculations.progress(List(4) { hygiene }, fields, quotas, "UTI GERAL 1", "2026-10")
        assertEquals(4, progress.metas.getValue("05").done); assertEquals(1, progress.done); assertEquals(1, progress.quota)
        assertEquals(0, MonitoringCalculations.progress(emptyList(), fields, quotas, "UTI GERAL 1", "2026-10").done)
    }
    @Test fun `03 novembro observacao gravada conta fora de UTI mesmo em branco e em UTI segue a regra completa`() {
        val blank = F.hygiene(emptyMap()).copy(professional = null, shift = null, adornment = null, technique = null)
        val complete = F.hygiene(mapOf("antes_contato" to MonitoringMetas.actions[0]))
        assertTrue(blank.hygieneDone("1A")); assertTrue(blank.hygieneDone("Utilidades"))
        assertFalse(blank.hygieneDone("UTI GERAL 1")); assertFalse(blank.hygieneDone("uti  cirúrgica"))
        assertTrue(complete.hygieneDone("UTI CIRURGICA")); assertTrue(complete.hygieneDone("1A"))
        assertFalse(F.patient().hygieneDone("1A"))
        val quotas = MonitoringMetas.all.associateWith { 20 }
        assertEquals(20, MonitoringCalculations.progress(List(20) { blank }, fields, quotas, "1A", "2026-10").metas.getValue("05").done)
        assertEquals(0, MonitoringCalculations.progress(List(20) { blank }, fields, quotas, "UTI GERAL 1", "2026-10").metas.getValue("05").done)
        assertEquals(0, MonitoringCalculations.calculate(listOf(blank), fields).hygiene.total.observed)
        assertEquals(100.0, MonitoringCalculations.calculate(listOf(blank, complete), fields).hygiene.total.percent)
    }
    @Test fun `UTI e palavra no nome do setor`() {
        for (name in listOf("UTI GERAL 1", "UTI CIRURGICA", " uti  geral ", "Uti Cirúrgica", "SALA UTI", "UTI-2")) assertTrue(MonitoringSectors.isIntensiveCare(name), name)
        for (name in listOf("Utilidades", "UTILIDADES", "1A", "ROUTING", "", "CUTI")) assertFalse(MonitoringSectors.isIntensiveCare(name), name)
    }
    @Test fun `tecnica exclui nao se aplica e adorno e contado por observacao`() {
        val h = F.hygiene(mapOf("antes_contato" to MonitoringMetas.actions[0]))
        val result = MonitoringCalculations.calculate(listOf(h, h.copy(technique = "NÃO SE APLICA", adornment = "SIM"), h.copy(technique = "TÉCNICA INCORRETA")), fields).hygiene
        assertEquals(50.0, result.correctTechnique); assertEquals(1, result.adornmentCount); assertEquals(33.3, result.adornmentPercent)
    }
    @Test fun `risco admissao sobre respostas e niveis sobre avaliados com mapeamento sem risco`() {
        val entries = listOf("ALTO", "BAIXO", "NÃO AVALIADO").map { F.patient(mapOf("06" to mapOf("escala_adm" to it, "diaria" to "SIM"), "07" to mapOf("risco_adm" to if (it == "NÃO AVALIADO") it else "SEM RISCO"))) }
        val c = MonitoringCalculations.calculate(entries, fields)
        assertEquals(66.7, c.fallRisk.assessedOnAdmission); assertEquals(50.0, c.fallRisk.levels["ALTO"])
        assertEquals(mapOf("BAIXO" to 1, "MÉDIO" to 0, "ALTO" to 1), c.fallRisk.levelCounts)
        assertEquals(2, c.pressureInjuryRisk.levelCounts["SEM RISCO"]); assertEquals(0, c.pressureInjuryRisk.levelCounts["ALTO"])
        assertEquals(100.0, c.result.pressureInjuryRisk["notAssessed"]); assertNull(c.result.pressureInjuryRisk["mediumRisk"])
        assertEquals(100.0, c.result.complianceIndicator["fallRiskAssessment"])
        assertEquals(66.7, c.result.complianceIndicator["fallRiskAssessmentAdmission"])
    }
    @Test fun `sem dados todos indicadores ficam null e nenhuma metrica vira zero`() {
        val c = MonitoringCalculations.calculate(emptyList(), fields)
        assertTrue((c.result.complianceIndicator.values + c.result.fallRisk.values + c.result.pressureInjuryRisk.values).all { it == null })
        assertNull(c.hygiene.correctTechnique); assertNull(c.hygiene.adornmentPercent)
    }
    @Test fun `needsReason unica excecao e proprio autor antes do envio`() {
        val entry = MonitoringEntry(UUID.randomUUID(), UUID.randomUUID(), F.patient(), F.user, F.at, F.user, F.at, fieldsVersion = 1)
        assertFalse(MonitoringCorrections.needsReason(F.user.id, false, entry))
        assertFalse(MonitoringCorrections.needsReason(F.user.id, true, null))
        assertTrue(MonitoringCorrections.needsReason(F.user.id, true, entry))
        assertTrue(MonitoringCorrections.needsReason(UUID.randomUUID(), false, entry))
        for (reason in listOf(null, "12345", "abcd", "a".repeat(301))) assertFailsWith<MonitoringReasonException> { MonitoringCorrections.requireReason(true, reason) }
        MonitoringCorrections.requireReason(true, "Conferido no prontuário fictício")
    }
    @Test fun `diff inclui datas paciente respostas e nao aplicavel com uma linha por campo`() {
        val before = F.patient(mapOf("01" to mapOf("pulseira" to "SIM")))
        val after = before.copy(name = "Paciente Fictício Beta", admissionDate = LocalDate.of(2026,10,1), monitoringDate = LocalDate.of(2026,10,17), notApplicable = mapOf("01" to true), answers = emptyMap())
        assertEquals(setOf("name", "admissionDate", "monitoringDate", "notApplicable.01", "answers.01.pulseira"), MonitoringCorrections.diff(before, after).map { it.field }.toSet())
    }
    @Test fun `valida paciente obrigatorio datas opcionais e alternativas desconhecidas`() {
        F.patient().validate(fields)
        assertFailsWith<ValidationException> { F.patient().copy(name = "").validate(fields) }
        assertFailsWith<ValidationException> { F.patient(mapOf("01" to mapOf("pulseira" to "TALVEZ"))).validate(fields) }
        assertFailsWith<ValidationException> { F.hygiene(mapOf("momento_invalido" to MonitoringMetas.actions[0])).validate(fields) }
    }
    @Test fun `distribuicao valida seis quantidades de zero a duzentos e competencia estrita`() {
        assertEquals(20, MonitoringMetas.defaultQuotas["05"])
        val unit = MonitoringDistribution(UUID.randomUUID(), "2026-10", F.sectorId, F.user)
        unit.validate()
        for (quotas in listOf(mapOf("01" to 15), MonitoringMetas.defaultQuotas + ("05" to 201), MonitoringMetas.defaultQuotas + ("01" to -1))) assertFailsWith<ValidationException> { unit.copy(quotas = quotas).validate() }
        for (month in listOf("2026-1", "2026-13", "1999-01")) assertFailsWith<ValidationException> { MonitoringCompetence.parse(month) }
    }
}
