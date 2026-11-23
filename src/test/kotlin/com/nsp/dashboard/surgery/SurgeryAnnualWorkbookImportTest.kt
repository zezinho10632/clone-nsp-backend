package com.nsp.dashboard.surgery

import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.authorization.AuthenticatedUser
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.shared.domain.ValidationException
import com.nsp.dashboard.surgery.adapter.spreadsheet.PoiSurgeryWorkbookReader
import com.nsp.dashboard.surgery.domain.SurgeryChecklist
import com.nsp.dashboard.surgery.usecase.authorization.SurgeryAccessPolicy
import com.nsp.dashboard.surgery.usecase.command.ImportSurgeryWorkbookUseCase
import com.nsp.dashboard.surgery.usecase.port.SurgeryImportPeriodPort
import com.nsp.dashboard.surgery.usecase.port.SurgeryRepositoryPort
import io.mockk.mockk
import io.mockk.every
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.junit.jupiter.api.Test
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.*

/** Planilha anual "CHECK LIST - CIRURGIA SEGURA 2026 JAN A DEZ": cabeçalhos reais, dados fictícios gerados aqui. */
class SurgeryAnnualWorkbookImportTest {
    private val manager = AuthenticatedUser(UUID.randomUUID(),"gestora@exemplo.test","Gestora Fictícia",Role.COLLABORATOR,setOf("SURGERY_CENTRAL_VIEW"))
    private val current = mockk<CurrentUserProvider> { every { require() } returns manager }
    private val store = linkedMapOf<String,SurgeryChecklist>()
    private val repository = object: SurgeryRepositoryPort {
        override fun list() = store.values.toList()
        override fun get(id: String) = store[id]
        override fun save(checklist: SurgeryChecklist) { store[checklist.id] = checklist }
    }
    private val closedMonths = mutableSetOf<String>()
    private val periods = object: SurgeryImportPeriodPort { override fun closed(sector: String, competence: String, lock: Boolean) = competence in closedMonths }
    private val batches = InMemorySurgeryBatches(store)
    private val aliases = InMemorySurgeryAliases()
    private val importer = ImportSurgeryWorkbookUseCase(PoiSurgeryWorkbookReader(),repository,SurgeryAccessPolicy(current),periods,
        mockk<RegisterAuditEntryUseCase>(relaxed = true),Clock.fixed(Instant.parse("2026-11-03T12:00:00Z"),ZoneOffset.UTC),
        batches,aliases)

    private val headers: List<String?> = listOf("ADMISSÃO","Data da coleta","REGISTRO","UNIDADE","SETOR","DATA DO PROCEDIMENTO","INICIAIS DO PACIENTE","NOME DO PACIENTE",
        "PACIENTE IGNORADO","TERMO DE CONSENTIMENTO DA CIRURGIA","TERMO DE CONSENTIMENTO DA ANESTESIA","SÍTIO CIRÚRGICO","PROCEDIMENTO","DEMARCAÇÃO DA LATERALIDADE",
        "ALERGIA / REAÇÃO CONHECIDA","ACESSO VENOSO PÉRVIO","MATERIAIS E EQUIPAMENTOS NECESSÁRIOS PARA CIRURGIA ESTÃO DISPONÍVEIS, TESTADOS E FUNCIONANTES",
        "DISPONÍVEL EM SALA OPERATÓRIA OPME","NECESSIDADE DE ANTIBIÓTICO PROFILÁTICO","FUNCIONAMENTO ADEQUADO DO EQUIPAMENTO ANESTÉSICO","MONITORIZAÇÃO DO PACIENTE",
        "MEDICAÇÕES ANESTÉSICAS EM SALA","PACIENTE POSSUI VIA AÉREA DIFICIL","SE SIM, EQUIPAMENTO PARA VIA AÉREA DIFÍCIL DISPONÍVEL",
        "RISCO DE PERDA SANGUÍNEA (>500ML EM ADULTO OU >7ML/KG EM CRIANÇA ATE 8 ANOS)","RESERVA DE SANGUE","RESERVA DE UTI","LEITO CONFIRMADO",
        "PROFILAXIA DE TEV INTRAOPERATÓRIA","RISCO DE HIPOTEMIA","AQUECEDOR DISPONÍVEL",null,
        "NOME E FUNÇÃO DA EQUIPE CIRÚRGICA QUE ATUARÁ NO PROCEDIMENTO","SÍTIO CIRÚRGICO","PROCEDIMENTO","ANTIBIÓTICO PROFILÁTICO ATÉ 60MIN ANTES DA INCISÃO (DEGERMAÇÃO)",
        "A ESTERILIZAÇÃO DOS INTRUMENTAIS ESTÁ ADEQUADA(EMBALAGEM INTEGRA, DATA DE VALIDADE E INTEGRADOR QUÍMICO)","CONTAGEM DE COMPRESSAS","CONTAGEM DE INSTRUMENTAIS",
        "CONTAGEM PERFURO",null,"PROCEDIMENTO CIRÚRGICO REALIZADO","CONTAGEM DE COMPRESSAS ESTÃO CORRETAS","CONTAGEM DE INSTRUMENTAIS ESTÃO CORRETAS",
        "CONTAGEM DE PERFURO ESTÃO CORRETAS","HOUVE AMOSTRA PARA BIÓPSIA","ESTÁ DEVIDAMENTE IDENTIFICADA","HOUVE ALGUM PROBLEMA COM EQUIPAMENTOS QUE DEVE SER RESOLVIDO",
        "HOUVE ALGUMA INTERCORRENCIA COM O PACIENTE","CUIDADOS IMPORTANTES PARA A RECUPERAÇÃO CIRÚRGICA","CUIDADOS IMPORTANTES PARA A RECUPERAÇÃO ANESTÉSICA",
        "ASSINATURA DO CONDUTOR DA LISTA","ANESTESISTA","CIRURGIÃO","ENFERMEIRA",null)
    /** Coluna (0-based) -> chave do catálogo; as colunas 11/12 e 33/34 têm o mesmo nome e só a posição no bloco as distingue. */
    private val keyOfColumn = mapOf(8 to "ignorado",9 to "termo_cir",10 to "termo_anest",11 to "sitio",12 to "procedimento",13 to "lateralidade",14 to "alergia",
        15 to "acesso",16 to "materiais",17 to "opme",18 to "atb_necessidade",19 to "equip_anest",20 to "monitorizacao",21 to "medicacoes",22 to "vad",23 to "vad_equip",
        24 to "perda_sangue",25 to "reserva_sangue",26 to "reserva_uti",27 to "leito",28 to "tev",29 to "hipotermia",30 to "aquecedor",
        32 to "equipe",33 to "to_sitio",34 to "to_procedimento",35 to "atb_60",36 to "esterilizacao",37 to "cont_compressas",38 to "cont_instrumentais",39 to "cont_perfuro",
        41 to "proc_realizado",42 to "so_compressas",43 to "so_instrumentais",44 to "so_perfuro",45 to "biopsia",46 to "biopsia_id",47 to "problema_equip",
        48 to "intercorrencia",49 to "cuidados_cir",50 to "cuidados_anest",51 to "ass_condutor",52 to "ass_anestesista",53 to "ass_cirurgiao",54 to "ass_enfermeira")

    private class Sheet(val name: String, val rows: List<List<Any?>>)
    private fun sheet(name: String, vararg rows: List<Any?>) = Sheet(name,rows.toList())
    private fun workbook(vararg sheets: Sheet): ByteArray = XSSFWorkbook().use { book ->
        val dateStyle = book.createCellStyle().also { it.dataFormat = book.creationHelper.createDataFormat().getFormat("dd/mm/yyyy") }
        for (sh in sheets) {
            val s = book.createSheet(sh.name)
            s.createRow(0).createCell(0).setCellValue("ANTES DA INDUÇÃO ANESTÉSICA")
            val h = s.createRow(1); headers.forEachIndexed { c,v -> if (v != null) h.createCell(c).setCellValue(v) }
            sh.rows.forEachIndexed { r,cells -> val row = s.createRow(r+2); cells.forEachIndexed { c,v -> when (v) {
                null -> {}
                is LocalDate -> row.createCell(c).also { it.setCellValue(v); it.cellStyle = dateStyle }
                else -> row.createCell(c).setCellValue(v.toString())
            } } }
        }
        ByteArrayOutputStream().also(book::write).toByteArray()
    }
    private fun line(record: String?, procedure: LocalDate?, sector: String = "CENTRO CIRÚRGICO", initials: String = "", name: String = "MARIA DA SILVA SANTOS",
        unit: String = "1B", answer: String = "SIM", overrides: Map<Int,String?> = emptyMap()): List<Any?> {
        val cells = MutableList<Any?>(55) { null }
        cells[0] = procedure; cells[1] = procedure; cells[2] = record; cells[3] = unit; cells[4] = sector; cells[5] = procedure; cells[6] = initials; cells[7] = name
        keyOfColumn.keys.forEach { cells[it] = answer }
        overrides.forEach { (c,v) -> cells[c] = v }
        return cells
    }
    private val sep = LocalDate.of(2026,9,10)
    private val oct = LocalDate.of(2026,10,5)

    @Test fun `cada coluna cai no item certo do catalogo, inclusive os nomes repetidos`() {
        keyOfColumn.forEach { (column,key) ->
            store.clear()
            val blank = keyOfColumn.keys.associateWith<Int,String?> { null }
            importer.execute(workbook(sheet("SET 2026",line("123",sep,overrides = blank + (column to "NÃO")))),"anual.xlsx",false)
            assertEquals(mapOf(key to "NÃO"),store.values.single().answers,"coluna $column")
        }
    }
    @Test fun `respostas SIM NAO NAO SE APLICA e o erro NAO SE APLCIA`() {
        importer.execute(workbook(sheet("SET 2026",line("1",sep,overrides = mapOf(13 to "NÃO SE APLICA",43 to "NÃO SE APLCIA",14 to "não",42 to "  Nao se aplica ")))),"anual.xlsx",false)
        val answers = store.values.single().answers
        assertEquals("NÃO SE APLICA",answers["lateralidade"]); assertEquals("NÃO SE APLICA",answers["so_instrumentais"])
        assertEquals("NÃO",answers["alergia"]); assertEquals("NÃO SE APLICA",answers["so_compressas"]); assertEquals("SIM",answers["termo_cir"])
        assertEquals("SIM",answers["ass_enfermeira"])
        assertFalse("nome" in answers)
    }
    @Test fun `resposta desconhecida e coluna fora do catalogo viram aviso`() {
        val result = importer.execute(workbook(sheet("SET 2026",line("1",sep,overrides = mapOf(13 to "TALVEZ")))),"anual.xlsx",true)
        assertTrue(result.issues.any { it.row == 3 && it.message.contains("resposta não reconhecida na coluna N") })
    }
    @Test fun `competencia vem da aba, id e estavel e setor e unidade vem das colunas`() {
        val result = importer.execute(workbook(sheet("SET 2026",line("123456",sep)),sheet("OUT 2026",line("654321",oct,sector = "HOSPITAL DO HOMEM",unit = "UTI CIRÚRGICA"))),"anual.xlsx",false)
        assertEquals(listOf("2026-09" to 1,"2026-10" to 1),result.months.map { it.competence to it.created })
        val byRecord = store.values.associateBy { it.record }
        assertEquals(Triple("2026-09","CC","1B"),byRecord.getValue("123456").let { Triple(it.competence,it.sector,it.unit) })
        assertEquals(Triple("2026-10","HH","UTI CIRÚRGICA"),byRecord.getValue("654321").let { Triple(it.competence,it.sector,it.unit) })
        assertTrue(store.keys.all { it.startsWith("A") })
        assertEquals("2026-09-10",byRecord.getValue("123456").procedureDate); assertEquals("planilha",byRecord.getValue("123456").origin)
    }
    @Test fun `so iniciais - usa a coluna de iniciais e cai no nome quando vazia`() {
        importer.execute(workbook(sheet("SET 2026",line("1",sep,initials = "m.s.s"),line("2",sep,initials = "",name = "JOSÉ PEREIRA DA LIMA"),
            line("3",sep,initials = "MSS"),line("4",sep,initials = "MARIA SILVA"))),"anual.xlsx",false)
        assertEquals(listOf("MSS","JPL","MSS","MS"),store.values.sortedBy { it.record }.map { it.initials })
        assertFalse(store.values.joinToString { it.toString() }.contains("SILVA",true))
    }
    @Test fun `iniciais com nome curto nunca grava o nome inteiro`() {
        importer.execute(workbook(sheet("SET 2026",line("1",sep,initials = "ANA LIMA"),line("2",sep,initials = "JOSE LUIZ"),line("3",sep,initials = "A.M.S.M."),
            line("4",sep,initials = "C M S"),line("5",sep,initials = "AMSM"),line("6",sep,initials = "",name = "ANA LIMA"))),"anual.xlsx",false)
        assertEquals(listOf("AL","JL","AMSM","CMS","AMSM","AL"),store.values.sortedBy { it.record }.map { it.initials })
    }
    @Test fun `linha sem registro e sem data e ignorada sem aviso, so com um dos dois entra`() {
        val empty = MutableList<Any?>(55) { null }.also { it[3] = "1A"; it[8] = "SIM" }
        val result = importer.execute(workbook(sheet("SET 2026",empty,line(null,sep),line("77",null),empty)),"anual.xlsx",false)
        assertEquals(2,store.size); assertEquals(2,result.months.sumOf { it.created })
        assertTrue(result.issues.isEmpty(),result.issues.toString())
    }
    @Test fun `data do procedimento em outro mes mantem a aba e avisa na linha`() {
        val result = importer.execute(workbook(sheet("SET 2026",line("1",oct))),"anual.xlsx",false)
        assertEquals("2026-09",store.values.single().competence)
        assertTrue(result.issues.any { it.row == 3 && it.message.contains("fora do mês da aba") })
    }
    @Test fun `filtro de setor pula as outras linhas com aviso agregado e o ensaio conta por setor`() {
        val book = workbook(sheet("SET 2026",line("1",sep),line("2",sep),line("3",sep,sector = "HOSPITAL DO HOMEM"),line("4",sep,sector = "HOSPITAL DO HOMEM")))
        val all = importer.execute(book,"anual.xlsx",true)
        assertEquals(listOf("CC" to 2,"HH" to 2),all.sectors.map { it.sector to it.rows }); assertEquals(4,all.months.sumOf { it.created })
        val cc = importer.execute(book,"anual.xlsx",false,"cc")
        assertEquals(2,cc.months.sumOf { it.created }); assertEquals(setOf("1","2"),store.values.map { it.record }.toSet())
        assertTrue(cc.issues.any { it.row == 0 && it.message == "2 linhas de HOSPITAL DO HOMEM puladas" },cc.issues.toString())
        assertFailsWith<ValidationException> { importer.execute(book,"anual.xlsx",true,"XX") }
    }
    @Test fun `reimportar nao duplica e mudanca vira atualizacao`() {
        val book = workbook(sheet("SET 2026",line("1",sep),line("2",sep)),sheet("OUT 2026",line("3",oct)))
        assertEquals(3,importer.execute(book,"anual.xlsx",false).months.sumOf { it.created })
        val again = importer.execute(book,"anual.xlsx",false)
        assertEquals(listOf(0,0,3),listOf(again.months.sumOf { it.created },again.months.sumOf { it.updated },again.months.sumOf { it.unchanged }))
        assertEquals(3,store.size)
        val changed = importer.execute(workbook(sheet("SET 2026",line("1",sep,overrides = mapOf(14 to "NÃO")),line("2",sep))),"anual.xlsx",true)
        assertEquals(listOf(1,1),listOf(changed.months.sumOf { it.updated },changed.months.sumOf { it.unchanged }))
    }
    @Test fun `mesmo paciente e data gera um checklist por linha inclusive identicas e recarga iguala`() {
        for (secondAnswer in listOf("SIM","NÃO")) {
            store.clear()
            val book = workbook(sheet("OUT 2026",line("123",oct),line("123",oct,answer = secondAnswer)))
            val preview = importer.execute(book,"anual.xlsx",true,"CC")
            assertTrue(store.isEmpty())
            assertEquals(listOf(2,0,0,0),preview.months.single().let { listOf(it.created,it.updated,it.unchanged,it.skipped) })
            assertEquals(preview,importer.execute(book,"anual.xlsx",false,"CC").copy(batchId = null))
            assertTrue(preview.issues.none { it.message.contains("Linha repetida") })
            fun id(key: String) = "A" + MessageDigest.getInstance("SHA-256").digest(key.toByteArray()).joinToString("") { "%02x".format(it) }.take(38)
            val oldId = id("CC|123|2026-10-05|OUT 2026")
            val secondId = id("CC|123|2026-10-05|OUT 2026|2")
            assertEquals(setOf(oldId,secondId),store.keys)
            assertEquals(secondAnswer,store.getValue(secondId).answers["termo_cir"])
            val again = importer.execute(book,"anual.xlsx",true,"CC")
            assertEquals(listOf(0,0,2,0),again.months.single().let { listOf(it.created,it.updated,it.unchanged,it.skipped) })
            val saved = store.toMap()
            assertEquals(again,importer.execute(book,"anual.xlsx",false,"CC").copy(batchId = null))
            assertEquals(saved,store)
        }
    }
    @Test fun `segunda ocorrencia nao reconcilia com a primeira ja gravada mesmo quando igual`() {
        importer.execute(workbook(sheet("OUT 2026",line("123",oct))),"anual.xlsx",false)
        val first = store.values.single()
        val book = workbook(sheet("OUT 2026",line("123",oct),line("123",oct,answer = "NÃO")))
        val preview = importer.execute(book,"anual.xlsx",true)
        assertEquals(listOf(1,0,1,0),preview.months.single().let { listOf(it.created,it.updated,it.unchanged,it.skipped) })
        assertEquals(preview,importer.execute(book,"anual.xlsx",false).copy(batchId = null))
        assertEquals(first,store[first.id])
        assertEquals(2,store.size)
    }
    @Test fun `historico reconciliado uma unica vez reserva o id da segunda ocorrencia na recarga`() {
        for (answer in listOf("SIM","NÃO")) {
            store.clear()
            importer.execute(workbook(sheet("OUT 2026",line("123",oct,answer = answer))),"anual.xlsx",false)
            val old = store.values.single().copy(id = "HISTORICO")
            store.clear(); store[old.id] = old
            val book = workbook(sheet("OUT 2026",line("123",oct),line("123",oct,answer = "NÃO")))
            val preview = importer.execute(book,"anual.xlsx",true)
            assertEquals(1,preview.months.single().created)
            assertEquals(1,preview.months.single().let { it.updated + it.unchanged })
            assertEquals(preview,importer.execute(book,"anual.xlsx",false).copy(batchId = null))
            assertEquals("SIM",store.getValue(old.id).answers["termo_cir"])
            val again = importer.execute(book,"anual.xlsx",false)
            assertEquals(listOf(0,0,2,0),again.months.single().let { listOf(it.created,it.updated,it.unchanged,it.skipped) })
        }
    }
    @Test fun `mais de um historico anual correspondente continua ambiguo`() {
        importer.execute(workbook(sheet("OUT 2026",line("123",oct))),"anual.xlsx",false)
        val row = store.values.single()
        store.clear(); store["H1"] = row.copy(id = "H1"); store["H2"] = row.copy(id = "H2")
        val saved = store.toMap()
        val result = importer.execute(workbook(sheet("OUT 2026",line("123",oct))),"anual.xlsx",false)
        assertEquals(1,result.months.single().skipped)
        assertTrue(result.issues.any { it.message.contains("Mais de um checklist histórico") })
        assertEquals(saved,store)
    }
    @Test fun `checklist do Forms ja gravado conta como igual ou muda, nunca como novo, e o lancado na tela e preservado`() {
        val row = line("555",sep,initials = "OUTRAS")
        importer.execute(workbook(sheet("SET 2026",row)),"anual.xlsx",false)
        val annual = store.values.single()
        store.clear(); store["P-FORMS"] = annual.copy(id = "P-FORMS",initials = "MSS")
        val result = importer.execute(workbook(sheet("SET 2026",row)),"anual.xlsx",false)
        assertEquals(listOf(0,1,1),listOf(result.months.sumOf { it.created },result.months.sumOf { it.updated }+result.months.sumOf { it.unchanged }, store.size))
        assertEquals("P-FORMS",store.keys.single())
        store.clear(); store["TELA1"] = annual.copy(id = "TELA1",origin = "sistema",answers = mapOf("alergia" to "SIM"))
        val kept = importer.execute(workbook(sheet("SET 2026",row,row)),"anual.xlsx",false)
        assertEquals(2,kept.months.single().skipped)
        assertEquals("SIM",store.getValue("TELA1").answers["alergia"]); assertEquals(1,store.size)
        assertTrue(kept.issues.any { it.message.contains("lançado na tela") })
    }
    @Test fun `mes fechado nao entra`() {
        closedMonths += "2026-09"
        val result = importer.execute(workbook(sheet("SET 2026",line("1",sep)),sheet("OUT 2026",line("2",oct))),"anual.xlsx",false)
        assertEquals(1,store.size); assertEquals(1,result.months.first { it.competence == "2026-09" }.skipped)
        assertTrue(result.issues.any { it.row == 3 && it.message.contains("Mês fechado") })
    }
    @Test fun `abas que nao sao mes sao ignoradas com aviso e arquivo sem aba de mes e recusado`() {
        val result = importer.execute(workbook(sheet("SET 2026",line("1",sep)),sheet("RESUMO")),"anual.xlsx",true)
        assertTrue(result.issues.any { it.message.contains("RESUMO") && it.message.contains("ignorada") })
        assertFailsWith<ValidationException> { importer.execute(workbook(sheet("RESUMO")),"anual.xlsx",true) }
    }
}
