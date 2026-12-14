package com.nsp.dashboard.surgery

import com.nsp.dashboard.surgery.domain.*
import com.nsp.dashboard.shared.domain.ValidationException
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.UUID
import kotlin.test.*

class SurgeryRulesTest {
    private fun rec(answers: Map<String,String> = emptyMap(), sector: String? = "HH", unit: String? = "1B", comp: String = "2026-01", id: String = "F1", origin: String = "planilha") =
        SurgeryChecklist(id,comp,origin,sector,unit,answers = answers)
    /** Checklist lançado na tela: todas as perguntas aplicáveis contam. */
    private fun screen(answers: Map<String,String> = emptyMap(), comp: String = "2026-11", id: String = "T1", sector: String? = "HH", unit: String? = "1B") = rec(answers,sector,unit,comp,id,"sistema")
    private fun kind(r: SurgeryChecklist, key: String) = SurgeryRules.kindOf(r,SurgeryCatalog.questions.first { it.key == key })
    @Test fun `LGPD nome ficticio completo vira iniciais`() {
        assertEquals("ACE", SurgeryRules.validate(SurgeryInput("HH","1B","2026-11-03",initials = "Ágata de Çedro Élios")).initials)
    }
    @Test fun `catalogo tem 46 perguntas e os seis condicionais originais`() {
        assertEquals(46,SurgeryCatalog.questions.size)
        assertEquals(listOf("signin","timeout","signout","assinaturas"),SurgeryCatalog.moments.map { it.id })
        assertEquals(listOf("vad_equip","reserva_sangue","leito","aquecedor","atb_60","biopsia_id"),SurgeryCatalog.questions.filter { it.whenCondition != null }.map { it.key })
        assertEquals(23,SurgeryCatalog.units.size)
    }
    @Test fun `score exclui perfil vazios NA e condicionais fora de aplicacao`() {
        val r = rec(mapOf("nome" to "SIM","termo_cir" to "NÃO","termo_anest" to "SIM","sitio" to "NÃO SE APLICA",
            "ignorado" to "SIM","vad" to "NÃO","vad_equip" to "NÃO","biopsia" to "SIM","biopsia_id" to "NÃO"))
        // nome + termo_anest = 2 SIM; termo_cir + biopsia_id = 2 NÃO.
        assertEquals(SurgeryScore(2,4,50.0),SurgeryRules.recordScore(r))
        assertEquals(SurgeryScore(2,3,66.7),SurgeryRules.recordScore(r,"signin"))
        assertEquals(2,SurgeryRules.recordScore(r).failures)
        assertNull(SurgeryRules.recordScore(rec()).pct)
        assertEquals(16.7,SurgeryRules.pct(1,6))
        assertEquals(81.3,SurgeryRules.pct(13,16))
    }
    /** 25 perguntas de conformidade sem condição: 18 SIM, 6 NÃO SE APLICA e 1 [last]. */
    private fun twentyFive(last: String?, comp: String): SurgeryChecklist {
        val keys = SurgeryCatalog.questions.filter { it.kind == "conf" && it.whenCondition == null }.take(25).map { it.key }
        val answers = keys.mapIndexedNotNull { i, k -> when { i < 18 -> k to "SIM"; i < 24 -> k to "NÃO SE APLICA"; else -> last?.let { k to it } } }.toMap()
        return screen(answers,comp)
    }
    @Test fun `exemplo 25 total 6 NA 18 SIM da 94,74 a partir de 2026-11 com Nao preenchido ou com NAO`() {
        // O catálogo tem 29 perguntas de conformidade sem condição: as 4 além das 25 ficam como NÃO SE APLICA para o exemplo fechar em 25.
        val keys = SurgeryCatalog.questions.filter { it.kind == "conf" && it.whenCondition == null }.take(25).map { it.key }
        val only = SurgeryCatalog.questions.filter { it.kind == "conf" && it.whenCondition == null && it.key !in keys }.map { it.key }
        for (last in listOf("NÃO PREENCHIDO","NÃO")) {
            val r = twentyFive(last,"2026-11").let { c -> c.copy(answers = c.answers + only.associateWith { "NÃO SE APLICA" }) }
            val score = SurgeryRules.recordScore(r)
            assertEquals(SurgeryScore(18,19,94.7),score)
            assertEquals(94.74,Math.round(score.yes.toDouble() / score.base * 10000) / 100.0)
        }
        // Célula vazia conta como Não preenchido: mesmo resultado.
        val blank = twentyFive(null,"2026-11").let { c -> c.copy(answers = c.answers + only.associateWith { "NÃO SE APLICA" }) }
        assertEquals(SurgeryScore(18,19,94.7),SurgeryRules.recordScore(blank))
    }
    @Test fun `competencia 2026-10 mantem o calculo antigo e 2026-11 conta vazio e texto a parte`() {
        val answers = mapOf("nome" to "SIM","termo_cir" to "NÃO PREENCHIDO","termo_anest" to "","sitio" to "NÃO SE APLICA")
        // 2026-10: o texto da planilha era gravado como NÃO; vazio fica fora.
        for (origin in listOf("planilha","sistema")) assertEquals(SurgeryScore(1,2,50.0),SurgeryRules.recordScore(rec(answers,comp = "2026-10",origin = origin),"signin"))
        // 2026-11, tela, no momento Sign in: as perguntas de conformidade sem condição, menos 1 N/A, entram no denominador.
        val new = SurgeryRules.recordScore(screen(answers),"signin")
        assertEquals(1,new.yes)
        assertEquals(SurgeryCatalog.moments.first { it.id == "signin" }.questions.count { it.kind == "conf" && it.whenCondition == null } - 1,new.base)
        assertFalse(SurgeryRules.unfilledRule("2026-10")); assertTrue(SurgeryRules.unfilledRule("2026-11")); assertTrue(SurgeryRules.unfilledRule("2027-01"))
    }
    @Test fun `Forms 2026-11 com acesso e OPME vazios deixa essas perguntas fora da conta`() {
        val forms = rec(mapOf("nome" to "SIM"),comp = "2026-11",id = "Pabc")
        for (key in listOf("acesso","opme","equip_anest","medicacoes")) assertEquals(SurgeryAnswerKind.BLANK,kind(forms,key),key)
        // Pergunta que o Forms traz (2, 2.1, 5, assinaturas) e ficou vazia: Não preenchido.
        for (key in listOf("termo_cir","termo_anest","materiais","ass_condutor")) assertEquals(SurgeryAnswerKind.UNFILLED,kind(forms,key),key)
        // Coluna ensinada: a carga grava o texto na pergunta que o Forms não traz, e ele conta; em 2026-10 continua valendo NÃO.
        assertEquals(SurgeryAnswerKind.UNFILLED,kind(forms.copy(answers = mapOf("acesso" to "NÃO PREENCHIDO")),"acesso"))
        assertEquals(SurgeryAnswerKind.NO,kind(forms.copy(competence = "2026-10",answers = mapOf("acesso" to "NÃO PREENCHIDO")),"acesso"))
        // Condicional que o Forms não traz continua fora mesmo com a mãe SIM; a que ele traz entra.
        val mother = forms.copy(answers = forms.answers + ("vad" to "SIM") + ("hipotermia" to "SIM") + ("perda_sangue" to "NÃO"))
        assertEquals(SurgeryAnswerKind.BLANK,kind(mother,"vad_equip")); assertEquals(SurgeryAnswerKind.UNFILLED,kind(mother,"aquecedor"))
        val keys = SurgeryCatalog.questions.filter { it.kind == "conf" && it.applies(mother.answers) }.map { it.key }
        // Base do checklist = só as perguntas de conformidade do Forms que se aplicam.
        val expected = keys.count { it in SurgeryFormsQuestions.keys }
        assertEquals(SurgeryScore(1,expected,SurgeryRules.pct(1,expected)),SurgeryRules.recordScore(mother))
        // Pergunta condicional com mãe não SIM não se aplica: fica fora, mesmo no Forms.
        assertFalse(SurgeryCatalog.questions.first { it.key == "aquecedor" }.applies(mapOf("hipotermia" to "NÃO")))    }
    @Test fun `tela 2026-11 com acesso vazio conta Nao preenchido e ate 2026-10 nada muda`() {
        assertEquals(SurgeryAnswerKind.UNFILLED,kind(screen(),"acesso"))
        assertEquals(SurgeryAnswerKind.UNFILLED,kind(screen(),"opme"))
        assertEquals(SurgeryAnswerKind.BLANK,kind(screen(),"alergia"))   // perfil (info) continua fora
        // Condicional: só quando a mãe é SIM.
        assertEquals(SurgeryAnswerKind.UNFILLED,kind(screen(mapOf("vad" to "SIM")),"vad_equip"))
        assertFalse(SurgeryCatalog.questions.first { it.key == "vad_equip" }.applies(mapOf("vad" to "NÃO")))
        // Fronteira: em 2026-10 vazio fica fora na tela e no Forms; em 2026-11 só muda onde a pergunta existe.
        for (origin in listOf("sistema","planilha")) {
            val oct = rec(comp = "2026-10",origin = origin)
            assertTrue(SurgeryCatalog.questions.all { kind(oct,it.key) == SurgeryAnswerKind.BLANK })
            assertNull(SurgeryRules.recordScore(oct).pct)
        }
        assertEquals(SurgeryAnswerKind.UNFILLED,kind(screen(comp = "2026-11"),"acesso"))
        assertEquals(SurgeryAnswerKind.BLANK,kind(rec(comp = "2026-11",id = "Pabc"),"acesso"))
        assertEquals(SurgeryAnswerKind.BLANK,kind(screen(comp = "2026-10"),"acesso"))
    }
    @Test fun `planilha anual 2026-11 conta so as perguntas que o leitor anual le`() {
        val annual = rec(comp = "2026-11",id = "Aabc")
        assertEquals(SurgeryForm.ANNUAL,annual.form)
        for (key in listOf("acesso","opme","termo_cir")) assertEquals(SurgeryAnswerKind.UNFILLED,kind(annual,key),key)
        assertEquals(SurgeryAnswerKind.BLANK,kind(annual,"nome"))   // a anual não tem coluna do nome
        assertEquals(SurgeryAnswerKind.BLANK,kind(rec(comp = "2026-10",id = "Aabc"),"acesso"))
        // As chaves do domínio são as do leitor anual.
        assertEquals(com.nsp.dashboard.surgery.adapter.spreadsheet.PoiSurgeryAnnualSheetReader.LAYOUT.flatten().map { it.first }.toSet(),SurgeryAnnualQuestions.keys)
    }
    @Test fun `momento geral setor unidade mes pergunta e perfeitos usam a mesma regra`() {
        // Tela 2026-11: 25 perguntas, 6 N/A, 18 SIM e 1 vazia => 18 ÷ 19 = 94,7. As outras 4 de conformidade sem condição ficam N/A.
        val keys = SurgeryCatalog.questions.filter { it.kind == "conf" && it.whenCondition == null }.map { it.key }
        val answers = keys.mapIndexedNotNull { i, k -> when { i < 18 -> k to "SIM"; i < 24 || i >= 25 -> k to "NÃO SE APLICA"; else -> null } }.toMap()
        val tela = screen(answers)
        val s = SurgeryStatisticsCalculator.calculate(listOf(tela))
        assertEquals(SurgeryScore(18,19,94.7),SurgeryRules.recordScore(tela))
        assertEquals(SurgeryScore(18,19,94.7),s.compliance.overall); assertEquals(SurgeryScore(18,19,94.7),s.compliance.hh); assertEquals(SurgeryScore(0,0,null),s.compliance.cc)
        assertEquals(listOf(94.7),s.byMonth.map { it.compliance }); assertEquals(listOf(94.7),s.units.map { it.compliance })
        assertEquals(18,s.moments.sumOf { it.overall.yes }); assertEquals(19,s.moments.sumOf { it.overall.base })
        for (m in s.moments) assertEquals(SurgeryRules.recordScore(tela,m.id),m.overall,m.id)
        val counts = s.questions.filter { it.question.kind == "conf" }.map { it.overall }
        assertEquals(18,counts.sumOf { it.yes }); assertEquals(19,counts.sumOf { it.base }); assertEquals(1,counts.sumOf { it.unfilled })
        assertEquals(0,s.perfect.n)
        // Forms 2026-11 com a mesma resposta no que o Forms traz e vazio no resto: o resto não entra em nenhum agregado.
        val forms = rec(SurgeryCatalog.questions.filter { it.key in SurgeryFormsQuestions.keys && it.kind == "conf" }.associate { it.key to "SIM" },comp = "2026-11",id = "Pabc")
        val sf = SurgeryStatisticsCalculator.calculate(listOf(forms))
        assertEquals(100.0,sf.compliance.overall.pct); assertEquals(SurgeryRules.recordScore(forms),sf.compliance.overall)
        assertEquals(listOf(100.0),sf.byMonth.map { it.compliance }); assertEquals(listOf(100.0),sf.units.map { it.compliance })
        for (m in sf.moments) assertEquals(SurgeryRules.recordScore(forms,m.id),m.overall,m.id)
        assertEquals(0,sf.questions.first { it.question.key == "acesso" }.overall.unfilled)
        assertEquals(0,sf.questions.first { it.question.key == "acesso" }.overall.base)
        // Perfeito: checklist completo da tela com um NÃO PREENCHIDO guardado não é perfeito; todo SIM é.
        val allYes = SurgeryCatalog.questions.associate { it.key to "SIM" }
        val perfect = SurgeryStatisticsCalculator.calculate(listOf(screen(allYes,id = "T1"),screen(allYes + ("termo_cir" to "NÃO PREENCHIDO"),id = "T2"))).perfect
        assertEquals(SurgeryPerfect(1,50.0,50.0,null),perfect)
    }
    @Test fun `estatistica por pergunta mistura as duas regras por competencia e perfeito exige tudo respondido`() {
        val all = SurgeryCatalog.questions.associate { it.key to "SIM" }
        val oct = rec(all + ("termo_cir" to ""),comp = "2026-10",id = "O")
        val nov = rec(all + ("termo_cir" to "NÃO PREENCHIDO") + ("termo_anest" to ""),comp = "2026-11",id = "N")
        val s = SurgeryStatisticsCalculator.calculate(listOf(oct,nov))
        val termo = s.questions.first { it.question.key == "termo_cir" }.overall
        assertEquals(SurgeryCount(0,0,0,1,1,1,0.0),termo)   // out: vazio fora (empty); nov: texto Não preenchido
        val anest = s.questions.first { it.question.key == "termo_anest" }.overall
        assertEquals(SurgeryCount(1,0,0,0,1,2,50.0),anest)   // out: SIM; nov: vazio = Não preenchido
        // Não preenchido impede o 100%, como o NÃO; em outubro o vazio continua fora da conta.
        assertEquals(0,SurgeryRules.recordScore(oct).failures); assertEquals(2,SurgeryRules.recordScore(nov).failures)
    }
    @Test fun `tela aceita NAO PREENCHIDO como resposta guardada`() {
        val v = SurgeryRules.validate(SurgeryInput("HH","1B","2026-11-06",answers = mapOf("termo_cir" to "NÃO PREENCHIDO")))
        assertEquals("NÃO PREENCHIDO",v.answers["termo_cir"])
    }
    @Test fun `momentos contam respostas de perfil mas so perguntas aplicaveis`() {
        assertEquals("pendente",SurgeryRules.momentState(rec(),"signin").state)
        val partial = rec(mapOf("ignorado" to "NÃO SE APLICA"))
        assertEquals(SurgeryMomentState(1,20,"parcial"),SurgeryRules.momentState(partial,"signin"))
        val full = rec(SurgeryCatalog.questions.associate { it.key to "NÃO SE APLICA" })
        assertTrue(SurgeryRules.isComplete(full))
        assertTrue(SurgeryCatalog.moments.all { SurgeryRules.momentState(full,it.id).state == "completo" })
        assertFalse(SurgeryRules.isComplete(partial))
    }
    @Test fun `validacao normaliza respostas sem inventar condicional com pai ausente`() {
        val v = SurgeryRules.validate(SurgeryInput("HH","  uti geral 1  ","2026-01-06",initials = "  a.b.cdefghijklmn ",record = "ABC 12.345-678901234",
            answers = mapOf("vad" to "NÃO","vad_equip" to "SIM","biopsia_id" to "NÃO","desconhecida" to "INVÁLIDA","nome" to "")))
        assertEquals("UTI GERAL 1",v.unit); assertEquals("ABC",v.initials); assertEquals("123456789012",v.record)
        assertEquals(mapOf("vad" to "NÃO","vad_equip" to "NÃO SE APLICA","biopsia_id" to "NÃO"),v.answers)
        for (q in SurgeryCatalog.questions.filter { it.whenCondition != null }) {
            val whenCondition = q.whenCondition!!
            val input = SurgeryInput("CC","1B","2026-02-01",answers = mapOf(whenCondition.key to "NÃO",q.key to "SIM"))
            assertEquals("NÃO SE APLICA",SurgeryRules.validate(input).answers[q.key])
        }
    }
    @Test fun `mensagens de validacao sao as do prototipo`() {
        fun message(i: SurgeryInput) = assertFailsWith<ValidationException> { SurgeryRules.validate(i) }.message
        val valid = SurgeryInput("HH","1B","2026-01-06")
        assertEquals("Escolha o setor: Hospital do Homem ou Centro Cirúrgico",message(valid.copy(sector = null)))
        assertEquals("Informe a unidade de origem do paciente",message(valid.copy(unit = " ")))
        assertEquals("Informe a data do procedimento",message(valid.copy(procedureDate = "06/01/2026")))
        assertEquals("Data inválida",message(valid.copy(collectionDate = "ontem")))
        assertEquals("Resposta inválida em \"Nome do paciente confirmado\"",message(valid.copy(answers = mapOf("nome" to "sim"))))
    }
    @Test fun `estatisticas ponderam denominadores e piores exigem conf com base cinco`() {
        val rs = (0 until 6).map { i -> rec(mapOf("nome" to if (i == 0) "SIM" else "NÃO", "termo_cir" to "SIM",
            "termo_anest" to if (i < 4) "NÃO" else "", "ignorado" to "NÃO", "vad" to "NÃO", "vad_equip" to "NÃO"),
            if (i < 3) "HH" else "CC",if (i < 4) "1B" else "1C",if (i < 3) "2026-01" else "2026-02", "F$i") }
        val s = SurgeryStatisticsCalculator.calculate(rs)
        // 7 SIM / (7 SIM + 9 NÃO), pooled (not average of checklist percentages).
        assertEquals(SurgeryScore(7,16,43.8),s.compliance.overall)
        assertEquals(listOf("2026-01","2026-02"),s.competences)
        assertEquals(listOf(44.4,42.9),s.byMonth.map { it.compliance })
        assertEquals(listOf("nome","termo_cir"),s.worst.map { it.key })
        assertEquals(listOf(16.7,100.0),s.worst.map { it.pct })
        assertEquals(5,s.worst.first().no)
        val conditional = s.questions.first { it.question.key == "vad_equip" }.overall
        assertEquals(SurgeryCount(0,0,0,0,0,0,null),conditional)
        assertEquals(listOf(4,2),s.units.map { it.n })
        assertEquals(0,s.complete); assertEquals(6,s.inProgress); assertNull(s.perfect.pct)
        assertEquals(listOf("1C"),SurgeryStatisticsCalculator.calculate(rs,SurgeryFilter(unit = "1C")).units.map { it.name })
        assertEquals(3,SurgeryStatisticsCalculator.calculate(rs,SurgeryFilter(from = "2026-02",sector = "CC")).total)
    }
    @Test fun `piores cinco sao estaveis por ordem de catalogo nos empates`() {
        val a = SurgeryCatalog.questions.associate { it.key to "NÃO" }
        val s = SurgeryStatisticsCalculator.calculate((1..5).map { rec(a,id = "F$it") })
        assertEquals(listOf("nome","termo_cir","termo_anest","sitio","procedimento"),s.worst.map { it.key })
    }
    @Test fun `perfeitos usam completos inclusive NA e qualidade preserva json vazio verdadeiro em JS`() {
        val allNA = SurgeryCatalog.questions.associate { it.key to "NÃO SE APLICA" }
        val ts = Instant.parse("2026-01-02T00:00:00Z")
        val rows = listOf(rec(allNA),rec(allNA + ("nome" to "NÃO"),sector = "CC",id = "F2"),
            rec(sector = null,unit = null,id = "F3").copy(invalidDates = emptyMap<String,String>(),createdAt = ts))
        val s = SurgeryStatisticsCalculator.calculate(rows)
        assertEquals(SurgeryPerfect(1,50.0,100.0,0.0),s.perfect)
        assertEquals(SurgeryQuality(1,1,1),s.quality); assertEquals(1,s.withoutSector); assertEquals(ts,s.last)
        assertEquals("Não informada",s.units.last().name)
        val empty = SurgeryStatisticsCalculator.calculate(emptyList())
        assertEquals(0,empty.total); assertNull(empty.compliance.overall.pct); assertNull(empty.last); assertTrue(empty.worst.isEmpty())
    }
    @Test fun `seed e deterministico tem seis meses e quatro checklists da colaboradora`() {
        val owner = UUID.fromString("00000000-0000-0000-0000-000000000001")
        val rows = SurgeryDevelopmentFixtures.generate(owner,"Colaboradora Fictícia")
        assertEquals(rows,SurgeryDevelopmentFixtures.generate(owner,"Colaboradora Fictícia"))
        assertEquals(36,rows.size); assertEquals(36,rows.map { it.id }.distinct().size)
        assertEquals((1..6).map { "2026-0$it" },rows.map { it.competence }.distinct())
        assertEquals(32,rows.count { it.origin == "planilha" && it.sheet != null && it.row != null })
        assertEquals(4,rows.count { it.origin == "sistema" && it.userId == owner })
        assertEquals(setOf("HH","CC"),rows.map { it.sector }.toSet())
        assertTrue(rows.all { it.unit in SurgeryCatalog.units }); assertTrue(rows.any { !SurgeryRules.isComplete(it) })
        assertEquals(SurgeryCatalog.answers.toSet(),rows.flatMap { it.answers.values }.toSet())
    }
}
