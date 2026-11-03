package com.nsp.dashboard.birth

import com.nsp.dashboard.birth.domain.*
import com.nsp.dashboard.birth.adapter.rest.BirthMapper
import com.nsp.dashboard.shared.domain.ValidationException
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.UUID
import kotlin.test.*

class BirthRulesTest {
    private fun rec(id: String = "F1", answers: Map<String,String> = emptyMap(), multi: Map<String,List<String>> = emptyMap()) =
        BirthChecklist(id,"2026-04","planilha",answers = answers,multi = multi)
    @Test fun `LGPD nome ficticio completo vira iniciais`() {
        assertEquals("ACE", BirthRules.validate(BirthInput("2026-11-03",initials = "Ágata de Çedro Élios")).initials)
    }
    @Test fun `multi conta um item com uma opcao e yn conta mesmo NAO sem detalhes`() {
        val r = rec(answers = mapOf("pulseira" to "NÃO","alergia" to "SIM"),multi = mapOf("categorias" to listOf("ENFERMEIRA")))
        assertEquals(34,BirthCatalog.questions.size)
        assertEquals(BirthFill(3,34,8.8),BirthRules.fillScore(r))
        assertEquals("parcial",BirthRules.fillScore(r,"signin").state)
        assertEquals("pendente",BirthRules.fillScore(r,"timeout").state)
        assertEquals("completo",BirthRules.fillScore(rec(multi = mapOf("assinaturas" to listOf("CONDUTOR"))),"assinaturas").state)
        assertEquals(BirthScore(0,1,0.0),BirthRules.confScore(r))
        val info = rec(answers = mapOf("alergia" to "SIM","sorologia" to "NÃO"))
        assertEquals(BirthScore(0,0,null),BirthRules.confScore(info))
        assertEquals(BirthScore(1,3,33.3),BirthRules.confScore(rec(answers = mapOf("pulseira" to "SIM","nome_ig" to "NÃO","termos" to "NÃO","alergia" to "SIM"))))
    }
    private fun withItems(n: Int): BirthChecklist {
        val qs = BirthCatalog.questions.take(n)
        return rec(answers = qs.filter { it.type != "multi" }.associate { it.key to if (it.type == "risk") "BAIXO RISCO" else "SIM" },
            multi = qs.filter { it.type == "multi" }.associate { it.key to it.options!!.take(1) })
    }
    @Test fun `faixas usam preenchimento arredondado e completos nao exigem conformidade`() {
        val records = listOf(34,31,30,24,23,1,0).mapIndexed { i,n -> withItems(n).copy(id = "F$i") }
        val s = BirthStatisticsCalculator.calculate(records)
        assertEquals(listOf(1,1,2,2,1),s.ranges.map { it.n })
        assertEquals(1,s.complete); assertEquals(14.3,s.completePct); assertEquals(1,s.blank); assertEquals(5,s.partial)
        assertEquals(143,s.fill.done); assertEquals(238,s.fill.total); assertEquals(60.1,s.fill.pct)
        val fullWithNo = withItems(34).copy(answers = withItems(34).answers + ("pulseira" to "NÃO"))
        assertEquals(1,BirthStatisticsCalculator.calculate(listOf(fullWithNo)).complete)
    }
    @Test fun `estatisticas ponderadas mensais info risco multi piores base minima e empates estaveis`() {
        val records = (0 until 6).map { i -> rec("F$i",mapOf("pulseira" to if (i == 0) "SIM" else "NÃO", "nome_ig" to "SIM", "alergia" to "SIM",
            "risco_hpp" to if (i%2 == 0) "BAIXO RISCO" else "ALTO RISCO") + if (i < 4) mapOf("procedimento" to "NÃO") else emptyMap(),
            if (i == 0) mapOf("categorias" to BirthCatalog.categories) else if (i == 1) mapOf("categorias" to listOf("ENFERMEIRA")) else emptyMap())
            .copy(competence = if (i < 3) "2026-04" else "2026-05",responsible = if (i < 4) "Responsável fictício 1" else null,
                userName = if (i == 4) "Responsável fictício 2" else null,bloodLossMl = if (i < 2) 100.0+i else null) }
        val s = BirthStatisticsCalculator.calculate(records)
        assertEquals(7,s.compliance.yes); assertEquals(16,s.compliance.base); assertEquals(43.8,s.compliance.pct)
        assertEquals(listOf(44.4,42.9),s.byMonth.map { it.compliance })
        assertEquals(listOf("pulseira","nome_ig"),s.worst.map { it.key }); assertEquals(16.7,s.worst.first().pct)
        assertEquals(listOf("termos","adornos","jejum","sorologia","equipe_sala"),s.leastFilled.map { it.key })
        val cat = s.questions.first { it.question.key == "categorias" }
        assertEquals(2,cat.filled); assertEquals(1,cat.all); assertEquals(listOf(100.0,50.0,50.0,50.0,50.0),cat.options!!.map { it.pct })
        val risk = s.questions.first { it.question.key == "risco_hpp" }
        assertEquals(listOf(50.0,0.0,50.0),risk.options!!.map { it.pct }); assertNull(risk.all)
        val info = s.questions.first { it.question.key == "alergia" }
        assertEquals(100.0,info.yesPct); assertNull(info.compliance); assertNull(info.monthlyCompliance)
        assertEquals(listOf("Responsável fictício 1","Responsável fictício 2","Não informado"),s.responsibles.map { it.name })
        assertEquals(BirthBloodLoss(2,101,101.0),s.bloodLoss)
        assertEquals(4,BirthStatisticsCalculator.calculate(records,BirthFilter(responsible = "Responsável fictício 1")).total)
        assertEquals(0,BirthStatisticsCalculator.calculate(records,BirthFilter(responsible = "Responsável fictício 2")).total)
        assertEquals(6,BirthStatisticsCalculator.calculate(records,BirthFilter(responsible = "all")).total)
        val tie = records.map { it.copy(answers = it.answers + ("nome_ig" to it.answers.getValue("pulseira"))) }
        assertEquals(listOf("pulseira","nome_ig"),BirthStatisticsCalculator.calculate(tie).worst.map { it.key })
    }
    @Test fun `piores limita cinco em ordem do catalogo e perda nao entra nos indicadores`() {
        val answers = BirthCatalog.questions.filter { it.kind == "conf" }.associate { it.key to "NÃO" }
        val records = (1..5).map { rec("F$it",answers).copy(bloodLossIc = 1.0) }
        val s = BirthStatisticsCalculator.calculate(records)
        assertEquals(BirthCatalog.questions.filter { it.kind == "conf" }.take(5).map { it.key },s.worst.map { it.key })
        assertTrue(s.worst.all { it.pct == 0.0 && it.no == 5 && it.base == 5 })
        assertEquals(BirthBloodLoss(0,null,null),s.bloodLoss)
        val onlyLoss = rec().copy(bloodLossMl = 0.0,bloodLossIc = 1.0)
        assertEquals(BirthFill(0,34,0.0),BirthRules.fillScore(onlyLoss))
        assertEquals(BirthScore(0,0,null),BirthRules.confScore(onlyLoss))
        assertEquals(BirthBloodLoss(1,0,0.0),BirthStatisticsCalculator.calculate(listOf(onlyLoss)).bloodLoss)
    }
    @Test fun `vazio preserva percentuais nulos e ordem de catalogo`() {
        val s = BirthStatisticsCalculator.calculate(emptyList())
        assertNull(s.fill.pct); assertNull(s.compliance.pct); assertNull(s.completePct)
        assertEquals(BirthBloodLoss(0,null,null),s.bloodLoss); assertTrue(s.worst.isEmpty()); assertTrue(s.competences.isEmpty())
        assertEquals(BirthCatalog.questions.take(5).map { it.key },s.leastFilled.map { it.key })
        assertTrue(s.questions.all { it.fill == null })
    }
    @Test fun `validacao normaliza somente campos e detalhes permitidos`() {
        val v = BirthRules.validate(BirthInput("2026-04-10","", " m.s ","FIC-123",
            mapOf("alergia" to "SIM","inst_inicial" to "SIM","comp_inicial" to "SIM","jejum" to "NÃO","pulseira" to "SIM","estranho" to "INVÁLIDO"),
            mapOf("alergia" to "  "+"a".repeat(130),"inst_inicial" to "a12-345678", "comp_inicial" to "abc","jejum" to "descartar","pulseira" to "descartar"),
            mapOf("categorias" to listOf("OBSTETRA","ENFERMEIRA","OBSTETRA","INVÁLIDA"),"assinaturas" to listOf("INVÁLIDA")),"350,5","1,2"))
        assertEquals("MS",v.initials); assertEquals("123",v.record); assertNull(v.collectionDate)
        assertEquals(mapOf("alergia" to "a".repeat(120),"inst_inicial" to "12345","comp_inicial" to ""),v.details)
        assertEquals(mapOf("categorias" to listOf("ENFERMEIRA","OBSTETRA")),v.multi)
        assertEquals(350.5,v.bloodLossMl); assertEquals(1.2,v.bloodLossIc); assertFalse("estranho" in v.answers)
        assertEquals(10000.0,BirthRules.validate(BirthInput("2026-04-10",bloodLossMl = 10000)).bloodLossMl)
        assertEquals(10.0,BirthRules.validate(BirthInput("2026-04-10",bloodLossIc = 10)).bloodLossIc)
        assertEquals("40",BirthRules.validate(BirthInput("2026-04-10",answers = mapOf("inst_inicial" to "SIM"),details = mapOf("inst_inicial" to 40.0))).details["inst_inicial"])
        assertEquals(0.0,BirthRules.validate(BirthInput("2026-04-10",bloodLossMl = "   ")).bloodLossMl)
        assertNull(BirthRules.validate(BirthInput("2026-04-10",bloodLossMl = "")).bloodLossMl)
    }
    @Test fun `mensagens de validacao iguais ao prototipo`() {
        fun error(v: BirthInput) = assertFailsWith<ValidationException> { BirthRules.validate(v) }.message
        assertEquals("Informe a data do parto",error(BirthInput()))
        assertEquals("Data da coleta inválida",error(BirthInput("2026-04-10","invalida")))
        assertEquals("Resposta inválida em \"Paciente com pulseira de identificação\"",error(BirthInput("2026-04-10",answers = mapOf("pulseira" to "NÃO SE APLICA"))))
        assertEquals("Resposta inválida em \"Estratificação de risco para perda sanguínea / HPP\"",error(BirthInput("2026-04-10",answers = mapOf("risco_hpp" to "SIM"))))
        for (value in listOf<Any>(-1,10001,"NaN","Infinity","abc","1f","1d","350,5,2")) assertEquals("Perda sanguínea inválida",error(BirthInput("2026-04-10",bloodLossMl = value)))
        assertEquals("Perda sanguínea inválida",error(BirthInput("2026-04-10",bloodLossIc = 10.1)))
    }
    @Test fun `resumo usa enviado textual como fallback e seed e ficticio deterministico`() {
        val r = rec().copy(submittedAt = "10/04/2026 12:00:00",responsible = "",userName = "Pessoa fictícia")
        assertEquals(r.submittedAt,BirthMapper.summary(r).createdAt); assertEquals("Pessoa fictícia",BirthMapper.summary(r).responsible)
        val now = Instant.parse("2026-04-10T12:00:00Z")
        assertEquals(now.toString(),BirthMapper.summary(r.copy(createdAt = now)).createdAt)
        val id = UUID.fromString("00000000-0000-0000-0000-000000000001")
        val seed = BirthDevelopmentFixtures.generate(id,"Colaboradora de Desenvolvimento")
        assertEquals(seed,BirthDevelopmentFixtures.generate(id,"Colaboradora de Desenvolvimento")); assertEquals(24,seed.size)
        assertEquals((4..9).map { "2026-%02d".format(it) },seed.map { it.competence }.distinct())
        assertEquals(3,seed.count { it.userId == id }); assertEquals(3,seed.count { it.origin == "sistema" })
    }
}
