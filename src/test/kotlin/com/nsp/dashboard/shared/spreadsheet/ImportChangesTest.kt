package com.nsp.dashboard.shared.spreadsheet

import com.nsp.dashboard.birth.domain.BirthChecklist
import com.nsp.dashboard.birth.domain.BirthChecklistDiff
import com.nsp.dashboard.shared.web.ImportChangesMapper
import com.nsp.dashboard.surgery.domain.SurgeryChecklist
import com.nsp.dashboard.surgery.domain.SurgeryChecklistDiff
import org.junit.jupiter.api.Test
import kotlin.test.*

/** Antes e depois da carga e do desfazer. Dados fictícios. */
class ImportChangesTest {
    @Test fun `a lista corta em 50 e conta todos`() {
        val collector = ImportChangeCollector<Int>()
        var built = 0
        repeat(120) { n -> collector.add(ImportChecklistRef("P.F.","2026-10-01",row = n)) { built++; n } }
        val list = collector.list()
        assertEquals(listOf(120,50,true,50),listOf(list.total,list.items.size,list.truncated,built))
        assertEquals((0 until 50).toList(),list.items)
        assertFalse(ImportChangeList(2,listOf(1,2)).truncated)
        val body = ImportChangesMapper.refs(ImportChangeList(120,listOf(ImportChecklistRef("R.S.","2026-10-14","CC","Centro Cirúrgico","1B",7))))
        assertEquals(listOf(120,true,"R.S.","2026-10-14","CC","Centro Cirúrgico","1B",7),
            body.items.single().let { listOf(body.total,body.truncated,it.initials,it.date,it.sector,it.sectorLabel,it.unit,it.row) })
    }

    @Test fun `ordena por data, linha e iniciais antes de cortar em 50`() {
        // 60 itens entregues de trás para frente e embaralhados: os 50 devolvidos têm de ser os 50 primeiros na ordem da tela.
        val refs = (1..20).flatMap { day -> listOf(ImportChecklistRef("B.B.","2026-10-%02d".format(day),row = 7),
            ImportChecklistRef("Z.Z.","2026-10-%02d".format(day),row = 3),ImportChecklistRef("A.A.","2026-10-%02d".format(day),row = 7)) }
        val collector = ImportChangeCollector<ImportChecklistRef>()
        refs.reversed().shuffled(java.util.Random(7)).forEach { ref -> collector.add(ref) { ref } }
        val list = collector.list()
        assertEquals(listOf(60,50,true),listOf(list.total,list.items.size,list.truncated))
        val expected = refs.sortedWith(compareBy<ImportChecklistRef>({ it.date },{ it.row },{ it.initials }))
        assertEquals(expected.take(50),list.items)
        assertEquals(listOf("Z.Z." to 3,"A.A." to 7,"B.B." to 7),list.items.take(3).map { it.initials to it.row })
        assertEquals("2026-10-17",list.items.last().date)
        // Sem data, sem linha e sem iniciais vão para o fim (como `sortedRefs` no frontend).
        val loose = ImportChangeCollector<ImportChecklistRef>()
        listOf(ImportChecklistRef(null,null),ImportChecklistRef("C.C.","2026-10-02"),ImportChecklistRef(null,"2026-10-02",row = 9),
            ImportChecklistRef("A.A.","2026-10-02"),ImportChecklistRef("D.D.","",row = 1),ImportChecklistRef("E.E.","2026-10-01")).forEach { ref -> loose.add(ref) { ref } }
        assertEquals(listOf("E.E.",null,"A.A.","C.C.","D.D.",null),loose.list().items.map { it.initials })
    }

    @Test fun `textos legiveis para respostas, datas, mes e numeros`() {
        assertEquals(listOf("Sim","Não","Não se aplica","Baixo risco",null,null),
            listOf("SIM","NÃO","NÃO SE APLICA","BAIXO RISCO",""," ").map(ImportChangeText::answer))
        assertEquals("14/10/2026",ImportChangeText.date("2026-10-14"))
        assertEquals("sem data",ImportChangeText.date("sem data"))
        assertEquals("outubro de 2026",ImportChangeText.month("2026-10"))
        assertEquals(listOf("500","1,2",null),listOf(ImportChangeText.number(500.0),ImportChangeText.number(1.2),ImportChangeText.number(null)))
    }

    @Test fun `Cirurgia mostra so o que muda e esconde registro e nomes das assinaturas`() {
        val before = SurgeryChecklist("c1","2026-10","planilha",sector = "CC",unit = "1B",procedureDate = "2026-10-14",initials = "R.S.",record = "111111",
            answers = mapOf("nome" to "SIM","vad" to "NÃO","termo_cir" to "SIM"),collaborators = mapOf("ass_condutor" to "Pessoa Fictícia Um"),row = 9)
        val after = before.copy(sector = "HH",procedureDate = "2026-11-02",competence = "2026-11",record = "222222",
            answers = mapOf("nome" to "SIM","vad" to "NÃO SE APLICA"),collaborators = mapOf("ass_condutor" to "Pessoa Fictícia Dois"))
        val changed = SurgeryChecklistDiff.changed(before,after,4)
        assertEquals(ImportChecklistRef("R.S.","2026-10-14","CC","Centro Cirúrgico","1B",4),changed.ref)
        assertEquals(listOf("competence","sector","procedureDate","record","termo_cir","vad","collaborators"),changed.fields.map { it.key })
        val byKey = changed.fields.associateBy { it.key }
        assertEquals(listOf("outubro de 2026","novembro de 2026"),byKey.getValue("competence").let { listOf(it.before,it.after) })
        assertEquals(listOf("Centro Cirúrgico","Hospital do Homem"),byKey.getValue("sector").let { listOf(it.before,it.after) })
        assertEquals(listOf("14/10/2026","02/11/2026"),byKey.getValue("procedureDate").let { listOf(it.before,it.after) })
        assertEquals(listOf("2","Sign in","Sim",null),byKey.getValue("termo_cir").let { listOf(it.number,it.group,it.before,it.after) })
        assertEquals(listOf("Não","Não se aplica"),byKey.getValue("vad").let { listOf(it.before,it.after) })
        for (key in listOf("record","collaborators")) assertEquals(listOf(true,null,null),byKey.getValue(key).let { listOf(it.textHidden,it.before,it.after) })
        assertFalse(changed.toString().contains("Fictícia")); assertFalse(changed.toString().contains("111111"))
        assertTrue(SurgeryChecklistDiff.fields(before,before).isEmpty())
    }

    @Test fun `Parto mostra quantidade e esconde complemento escrito`() {
        val before = BirthChecklist("b1","2026-10","planilha",birthDate = "2026-10-05",initials = "M.S.",record = "333333",
            answers = mapOf("alergia" to "SIM","inst_inicial" to "SIM","risco_hpp" to "BAIXO RISCO"),details = mapOf("alergia" to "texto fictício um","inst_inicial" to "12"),
            multi = mapOf("categorias" to listOf("ENFERMEIRA")),bloodLossMl = 500.0,row = 3)
        val after = before.copy(answers = before.answers + ("risco_hpp" to "ALTO RISCO"),details = mapOf("alergia" to "texto fictício dois","inst_inicial" to "14"),
            multi = mapOf("categorias" to listOf("ENFERMEIRA","OBSTETRA")),bloodLossMl = null)
        val changed = BirthChecklistDiff.changed(before,after)
        assertEquals(ImportChecklistRef("M.S.","2026-10-05",row = 3),changed.ref)
        val byKey = changed.fields.associateBy { it.key }
        assertEquals(setOf("alergia.detail","risco_hpp","categorias","inst_inicial.detail","bloodLossMl"),byKey.keys)
        assertEquals(listOf(true,null,null),byKey.getValue("alergia.detail").let { listOf(it.textHidden,it.before,it.after) })
        assertEquals(listOf("Baixo risco","Alto risco"),byKey.getValue("risco_hpp").let { listOf(it.before,it.after) })
        assertEquals(listOf("Enfermeira","Enfermeira, Obstetra"),byKey.getValue("categorias").let { listOf(it.before,it.after) })
        assertEquals(listOf("12","14","Contagem de instrumentos inicial: Quantidade"),byKey.getValue("inst_inicial.detail").let { listOf(it.before,it.after,it.label) })
        assertEquals(listOf("500",null),byKey.getValue("bloodLossMl").let { listOf(it.before,it.after) })
        assertFalse(changed.toString().contains("fictício")); assertFalse(changed.toString().contains("333333"))
    }
}
