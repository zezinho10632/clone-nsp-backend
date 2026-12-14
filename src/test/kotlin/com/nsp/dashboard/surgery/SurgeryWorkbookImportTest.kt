package com.nsp.dashboard.surgery

import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.authorization.AuthenticatedUser
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.shared.domain.AccessDeniedException
import com.nsp.dashboard.shared.domain.ValidationException
import com.nsp.dashboard.surgery.adapter.spreadsheet.PoiSurgeryWorkbookReader
import com.nsp.dashboard.surgery.domain.SurgeryAnswerKind
import com.nsp.dashboard.surgery.domain.SurgeryCatalog
import com.nsp.dashboard.surgery.domain.SurgeryChecklist
import com.nsp.dashboard.surgery.domain.SurgeryRules
import com.nsp.dashboard.surgery.usecase.authorization.SurgeryAccessPolicy
import com.nsp.dashboard.surgery.usecase.command.ImportSurgeryWorkbookUseCase
import com.nsp.dashboard.surgery.usecase.port.SurgeryImportPeriodPort
import com.nsp.dashboard.surgery.usecase.port.SurgeryRepositoryPort
import io.mockk.*
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.junit.jupiter.api.Test
import java.io.ByteArrayOutputStream
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.*

class SurgeryWorkbookImportTest {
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
    private val audit = mockk<RegisterAuditEntryUseCase>(relaxed = true)
    private val batches = InMemorySurgeryBatches(store)
    private val aliases = InMemorySurgeryAliases()
    private val importer = ImportSurgeryWorkbookUseCase(PoiSurgeryWorkbookReader(),repository,SurgeryAccessPolicy(current),periods,audit,
        Clock.fixed(Instant.parse("2026-11-03T12:00:00Z"),ZoneOffset.UTC),
        batches,aliases)

    /** The 50 real Forms headers (same order, trailing spaces included); only the answers in the rows are fictitious. */
    private val baseHeaders = listOf("Carimbo de data/hora","NOME COMPLETO DO PACIENTE","REGISTRO","DATA DE NASCIMENTO","DATA DO PROCEDIMENTO","UNIDADE CIRURGICA",
        "1. Sua identidade, local da cirurgia e procedimento a ser realizado   ","2. Termo de consentimento cirúrgico no prontuário  ",
        "2.1 Termo de consentimento anestésico no prontuário ","3. Sítio e/ou lateralidade demarcada ","SE SIM, QUAL?","4. Alergia/reação conhecida ",
        "5. Materiais e equipamentos necessários para cirurgia estão testados, disponíveis e funcionantes ","6. Necessidade de antibiótico profilático ",
        "7. Monitorização do paciente ","8. Risco perda sanguínea > 500ml em adultos ou >7ml/Kg em crianças até 8 anos) ","9. Reserva de sangue ",
        "10. Reserva de UTI ","11. Profilaxia de TEV intraoperatória ","12. Risco de hipotermia ","12.1 Aquecedor disponível ",
        "13. Equipe completa identificada confirma sítio cirúrgico e procedimento","14. Antibiótico profilático até 60 min antes da incisão (degermação) ",
        "15. Esterilização adequada dos instrumentais ","15. Esterilização adequada dos instrumentais  2","16. Contagem de compressas ",
        "17. Contagem de instrumentais ","18. Contagem de perfuros (agulhas e lâminas) ","19. Procedimento cirúrgico proposto foi realizado  ",
        "20. Contagem de compressas ","21. Contagem de instrumentais ","22. Contagem dos perfuros ","23. Houve amostra para biópsia ",
        "24. Houve algum problema com equipamentos ","25. Houve alguma intercorrência com o paciente ","26. Preocupações ou orientações pós-operatórias ",
        "ASSINATURA 1","ASSINATURA 2","ASSINATURA 3","ASSINATURA 4","RESPONSÁVEL PELA COLETA","DATA DA COLETA","CIRURGIA DE EMERGÊNCIA","UNIDADE HOSPITALAR",
        "DATA COLETA","DATA DA INTERNAÇÃO","MES DA COLETA","REGISTRO 2","DATA DO PROCEDIMENTO 2","CIRURGIA DE EMERGÊNCIA 2")
    private var extraHeaders = emptyList<String>()
    private val headers get() = baseHeaders + extraHeaders
    private fun line(stamp: String, name: String, record: String, procedure: String, collection: String, allergy: String = "NÃO",
        overrides: Map<Int,String> = emptyMap(), sector: String = "HOSPITAL DO HOMEM", unit: String = "1B"): List<String> {
        val cells = MutableList(50) { "" }
        cells[0] = stamp; cells[1] = name; cells[2] = record; cells[3] = "01/01/1980"; cells[4] = procedure; cells[5] = sector
        for (i in 6..35) cells[i] = "SIM"
        cells[10] = "Esquerdo"; cells[11] = allergy; cells[24] = ""
        cells[40] = "Enfermeira Fictícia"; cells[41] = collection; cells[43] = unit
        cells[44] = collection; cells[46] = "AGOSTO"; cells[47] = record; cells[48] = procedure
        overrides.forEach { (i,v) -> cells[i] = v }
        return cells + extraHeaders.map { "x" }
    }
    private fun workbook(vararg lines: List<String>, sheet: String = "Respostas ao formulário 1"): ByteArray = XSSFWorkbook().use { book ->
        val s = book.createSheet(sheet)
        (listOf(headers) + lines).forEachIndexed { r,cells -> val row = s.createRow(r); cells.forEachIndexed { c,v -> row.createCell(c).setCellValue(v) } }
        ByteArrayOutputStream().also(book::write).toByteArray()
    }
    private val a = line("03/08/2026 10:00:00","MARIA DA SILVA SANTOS","123456","03/08/2026","03/08/2026")
    private val b = line("04/09/2026 11:00:00","JOSE PEREIRA LIMA","654321","04/09/2026","04/09/2026")

    @Test fun `ensaio conta novos por mes e nao grava`() {
        val result = importer.execute(workbook(a,b),"fake.xlsx",true)
        assertEquals(listOf("2026-08" to 1,"2026-09" to 1),result.months.map { it.competence to it.created })
        assertTrue(store.isEmpty()); verify(exactly = 0) { audit.execute(any()) }
    }
    @Test fun `carregar grava, reimportar iguala sem duplicar e mudanca vira atualizacao`() {
        assertEquals(2,importer.execute(workbook(a,b),"fake.xlsx",false).months.sumOf { it.created })
        assertEquals(2,store.size)
        val again = importer.execute(workbook(a,b),"fake.xlsx",false)
        assertEquals(listOf(0,0,2),listOf(again.months.sumOf { it.created },again.months.sumOf { it.updated },again.months.sumOf { it.unchanged }))
        assertEquals(2,store.size)
        val changed = importer.execute(workbook(line("03/08/2026 10:00:00","MARIA DA SILVA SANTOS","123456","03/08/2026","03/08/2026",allergy = "SIM"),b),"fake.xlsx",true)
        assertEquals(1,changed.months.sumOf { it.updated }); assertEquals(1,changed.months.sumOf { it.unchanged })
        assertEquals(2,store.size)
    }
    private fun repeatedPatientWorkbook() = workbook(a,a.toMutableList().also { it[0] = "03/08/2026 11:00:00"; it[11] = "SIM" })

    @Test fun `Forms com carimbos diferentes cria duas cirurgias do mesmo paciente e recarga iguala`() {
        val book = repeatedPatientWorkbook()
        val preview = importer.execute(book,"fake.xlsx",true)
        assertTrue(store.isEmpty())
        assertEquals(listOf(2,0,0,0),preview.months.single().let { listOf(it.created,it.updated,it.unchanged,it.skipped) })
        assertEquals(preview,importer.execute(book,"fake.xlsx",false).copy(batchId = null))
        assertEquals(listOf("NÃO","SIM"),store.values.map { it.answers["alergia"] })
        val saved = store.toMap()
        val again = importer.execute(book,"fake.xlsx",true)
        assertEquals(listOf(0,0,2,0),again.months.single().let { listOf(it.created,it.updated,it.unchanged,it.skipped) })
        assertEquals(again,importer.execute(book,"fake.xlsx",false).copy(batchId = null))
        assertEquals(saved,store)
    }
    @Test fun `Forms nao reutiliza historico atualizado ou igualado por outra linha e recarga preserva ambos`() {
        for (allergy in listOf("NÃO","SIM")) {
            store.clear()
            importer.execute(workbook(a),"fake.xlsx",false)
            val old = store.values.single().copy(id = "HISTORICO",answers = store.values.single().answers + ("alergia" to allergy))
            store.clear(); store[old.id] = old
            val book = repeatedPatientWorkbook()
            val preview = importer.execute(book,"fake.xlsx",true)
            assertEquals(1,preview.months.single().created)
            assertEquals(1,preview.months.single().let { it.updated + it.unchanged })
            assertEquals(preview,importer.execute(book,"fake.xlsx",false).copy(batchId = null))
            assertEquals("NÃO",store.getValue(old.id).answers["alergia"])
            assertEquals(2,store.size)
            val again = importer.execute(book,"fake.xlsx",false)
            assertEquals(listOf(0,0,2,0),again.months.single().let { listOf(it.created,it.updated,it.unchanged,it.skipped) })
        }
    }
    @Test fun `Forms preserva ambiguidade entre historicos gravados`() {
        importer.execute(workbook(a),"fake.xlsx",false)
        val row = store.values.single()
        store.clear(); store["H1"] = row.copy(id = "H1"); store["H2"] = row.copy(id = "H2")
        val saved = store.toMap()
        val result = importer.execute(workbook(a),"fake.xlsx",false)
        assertEquals(1,result.months.single().skipped)
        assertTrue(result.issues.any { it.message.contains("Mais de um checklist histórico") })
        assertEquals(saved,store)
    }
    @Test fun `paciente fica so com iniciais e colaboradores mantem o nome`() {
        importer.execute(workbook(a.toMutableList().also { it[36] = "Enfermeira Fictícia" }),"fake.xlsx",false)
        val saved = store.values.single()
        assertEquals("MSS",saved.initials)
        assertFalse(saved.toString().contains("SILVA",true)); assertFalse(saved.toString().contains("1980"))
        assertEquals("Enfermeira Fictícia",saved.collaborators["RESPONSAVEL PELA COLETA"])
        assertEquals("Enfermeira Fictícia",saved.collaborators["ASSINATURA 1"])
    }
    private val signatureKeys = setOf("ass_condutor","ass_enfermeira","ass_anestesista","ass_cirurgiao")
    private fun signed(vararg roles: String) = a.toMutableList().also { cells ->
        (36..39).forEach { cells[it] = roles.getOrElse(it-36) { "" } }
    }
    private fun signatures() = store.values.single().answers.filterKeys { it in signatureKeys }

    @Test fun `quatro funcoes preenchem SIM independente da posicao e conservam colaboradores`() {
        val roles = listOf("CONDUTOR DA LISTA","ENFERMEIRA","ANESTESISTA","CIRURGIÃO")
        for (offset in 0..3) {
            store.clear()
            val rotated = roles.drop(offset) + roles.take(offset)
            val result = importer.execute(workbook(signed(*rotated.toTypedArray())),"fake.xlsx",false)
            assertEquals(signatureKeys.associateWith { "SIM" },signatures())
            assertTrue(result.issues.none { it.message.contains("Assinatura") })
            rotated.forEachIndexed { i,role -> assertEquals(role,store.values.single().collaborators["ASSINATURA ${i+1}"]) }
        }
    }
    @Test fun `assinaturas aceitam acento caixa espacos genero e plural`() {
        val variants = listOf(
            listOf(" condutor ","enfermeiro","anestesiologista","cirurgiao"),
            listOf(" condutora   da lista "," Enfermeira ","anestesistas","CIRURGIÃ"),
            listOf("CONDUTORES DA LISTA","ENFERMEIROS","ANESTESIOLOGISTAS","CIRURGIÕES"),
            listOf("CONDUTORAS","ENFERMEIRAS","ANESTESISTA","CIRURGIÃS"))
        variants.forEach { roles ->
            store.clear()
            val result = importer.execute(workbook(signed(*roles.toTypedArray())),"fake.xlsx",false)
            assertEquals(signatureKeys.associateWith { "SIM" },signatures())
            assertTrue(result.issues.none { it.message.contains("Assinatura") },result.issues.toString())
        }
    }
    @Test fun `NAO PREENCHIDO ou ausencia do condutor vira NAO e demais funcoes ficam SIM`() {
        for (missing in listOf("NÃO PREENCHIDO","Nao informou","NÃO INFORMADO","")) {
            store.clear()
            val result = importer.execute(workbook(signed(missing,"ENFERMEIRO","ANESTESISTA","CIRURGIÃO")),"fake.xlsx",false)
            assertEquals(signatureKeys.associateWith { if (it == "ass_condutor") "NÃO" else "SIM" },signatures())
            assertTrue(result.issues.none { it.message.contains("Assinatura não reconhecida") })
        }
        store.clear()
        importer.execute(workbook(signed("NÃO PREENCHIDO")),"fake.xlsx",false)
        assertEquals(signatureKeys.associateWith { "NÃO" },signatures())
    }
    @Test fun `quatro assinaturas vazias ficam em branco mesmo com responsavel pela coleta`() {
        importer.execute(workbook(signed(" ","","  ","")),"fake.xlsx",false)
        assertTrue(signatures().isEmpty())
        assertEquals("Enfermeira Fictícia",store.values.single().collaborators["RESPONSAVEL PELA COLETA"])
    }
    @Test fun `assinatura desconhecida avisa por linha e nao deduz funcao de tecnico ou nome`() {
        val roles = arrayOf("TÉCNICO DE ENFERMAGEM","TÉCNICA DE ENFERMAGEM","Enfermeira Fictícia","VALOR ESTRANHO")
        val result = importer.execute(workbook(signed(*roles)),"fake.xlsx",false)
        assertEquals(roles.map { "Assinatura não reconhecida: $it" },result.issues.filter { it.row == 2 }.map { it.message })
        assertEquals(signatureKeys.associateWith { "NÃO" },signatures())
        store.clear()
        importer.execute(workbook(signed("ENFERMEIRA","ENFERMEIRA","VALOR ESTRANHO")),"fake.xlsx",false)
        assertEquals(signatureKeys.associateWith { if (it == "ass_enfermeira") "SIM" else "NÃO" },signatures())
    }
    @Test fun `recarga preenche assinaturas antigas em branco com mesmo id e preserva checklist da tela`() {
        val bytes = workbook(signed("CONDUTOR","ENFERMEIRA","ANESTESISTA","CIRURGIÃO"))
        importer.execute(bytes,"fake.xlsx",false)
        val saved = store.values.single()
        val legacy = saved.copy(answers = saved.answers - signatureKeys)
        store[saved.id] = legacy
        val preview = importer.execute(bytes,"fake.xlsx",true)
        assertEquals(1,preview.months.single().updated)
        assertEquals(legacy,store.getValue(saved.id))
        assertEquals(preview,importer.execute(bytes,"fake.xlsx",false).copy(batchId = null))
        assertEquals(setOf(saved.id),store.keys)
        assertEquals(signatureKeys.associateWith { "SIM" },signatures())
        assertEquals(1,importer.execute(bytes,"fake.xlsx",false).months.single().unchanged)
        val screen = legacy.copy(origin = "sistema")
        store[saved.id] = screen
        val preserved = importer.execute(bytes,"fake.xlsx",false)
        assertEquals(1,preserved.months.single().skipped)
        assertTrue(preserved.issues.any { it.message.contains("lançado na tela preservado") })
        assertEquals(screen,store.getValue(saved.id))
    }
    @Test fun `mes fechado nao entra e vira aviso com a linha`() {
        closedMonths += "2026-08"
        val result = importer.execute(workbook(a,b),"fake.xlsx",false)
        assertEquals(1,store.size)
        assertEquals(1,result.months.first { it.competence == "2026-08" }.skipped)
        assertTrue(result.issues.any { it.row == 2 && it.message.contains("Mês fechado") })
    }
    @Test fun `coluna desconhecida, segunda coluna 15 e data errada viram avisos`() {
        extraHeaders = listOf("COLUNA INVENTADA")
        val result = importer.execute(workbook(line("05/10/2026 09:00:00","ANA SOUZA","111","31/02/2026","05/10/2026")),"fake.xlsx",true)
        // A coluna desconhecida vai para a pergunta "Qual pergunta é esta?" (pela letra) e não repete como aviso.
        assertEquals(listOf("AY" to "COLUNA INVENTADA"),result.columns.unknown.map { it.letter to it.title })
        assertTrue(result.issues.none { it.message.contains("AY") || it.message.contains("51") })
        assertTrue(result.issues.any { it.row == 1 && it.message.contains("Coluna Y repete a pergunta 15") })
        assertTrue(result.issues.any { it.row == 2 && it.message.contains("Data digitada errada na planilha") })
        assertEquals(1,result.months.sumOf { it.created })
    }
    @Test fun `cabecalhos reais mapeiam cada pergunta 1 a 26 sem aviso de coluna sem pergunta`() {
        val result = importer.execute(workbook(a),"fake.xlsx",false)
        assertEquals(listOf("Coluna Y repete a pergunta 15. O sistema usa a primeira e só olha esta quando a primeira está vazia. Não precisa fazer nada."),result.issues.map { it.message })
        val answers = store.values.single().answers
        val expected = listOf("nome","sitio","procedimento","termo_cir","termo_anest","lateralidade","alergia","materiais","atb_necessidade","monitorizacao",
            "perda_sangue","reserva_sangue","reserva_uti","tev","hipotermia","aquecedor","equipe","to_sitio","to_procedimento","atb_60","esterilizacao",
            "cont_compressas","cont_instrumentais","cont_perfuro","proc_realizado","so_compressas","so_instrumentais","so_perfuro","biopsia",
            "problema_equip","intercorrencia","cuidados_cir","cuidados_anest")
        expected.forEach { assertTrue(it in answers,"pergunta $it sem resposta") }
        // 'SE SIM, QUAL?' (texto do sítio), emergência e colunas auxiliares não geram aviso nem entram nas respostas.
        assertEquals(expected.toSet(),answers.keys)
    }
    @Test fun `cada numero cai na pergunta certa do catalogo`() {
        // Cada coluna recebe uma resposta própria só nela; apenas as chaves daquela pergunta podem aparecer.
        val perColumn = mapOf(6 to setOf("nome","sitio","procedimento"),7 to setOf("termo_cir"),8 to setOf("termo_anest"),9 to setOf("lateralidade"),
            11 to setOf("alergia"),12 to setOf("materiais"),13 to setOf("atb_necessidade"),14 to setOf("monitorizacao"),15 to setOf("perda_sangue"),
            16 to setOf("reserva_sangue"),17 to setOf("reserva_uti"),18 to setOf("tev"),19 to setOf("hipotermia"),20 to setOf("aquecedor"),
            21 to setOf("equipe","to_sitio","to_procedimento"),22 to setOf("atb_60"),23 to setOf("esterilizacao"),25 to setOf("cont_compressas"),
            26 to setOf("cont_instrumentais"),27 to setOf("cont_perfuro"),28 to setOf("proc_realizado"),29 to setOf("so_compressas"),
            30 to setOf("so_instrumentais"),31 to setOf("so_perfuro"),32 to setOf("biopsia"),33 to setOf("problema_equip"),34 to setOf("intercorrencia"),
            35 to setOf("cuidados_cir","cuidados_anest"))
        perColumn.forEach { (column,keys) ->
            store.clear()
            val blank = (6..35).associateWith { "" }
            importer.execute(workbook(line("03/08/2026 10:00:00","MARIA","123456","03/08/2026","03/08/2026",overrides = blank + (column to "NÃO"))),"fake.xlsx",false)
            assertEquals(keys,store.values.single().answers.keys,"coluna $column")
            assertTrue(store.values.single().answers.values.all { it == "NÃO" })
        }
    }
    @Test fun `primeira coluna 15 vale, a segunda so completa quando a primeira esta em branco`() {
        importer.execute(workbook(line("03/08/2026 10:00:00","MARIA","1","03/08/2026","03/08/2026",overrides = mapOf(24 to "NÃO"))),"fake.xlsx",false)
        assertEquals("SIM",store.values.single().answers["esterilizacao"])
        store.clear()
        importer.execute(workbook(line("03/08/2026 10:00:00","MARIA","1","03/08/2026","03/08/2026",overrides = mapOf(23 to "",24 to "SIM"))),"fake.xlsx",false)
        assertEquals("SIM",store.values.single().answers["esterilizacao"])
    }
    @Test fun `NAO PREENCHIDO vira NAO e tira a conformidade, NEGA na alergia vira NAO sem falha e emergencia vazia nao gera nada`() {
        val clean = importer.execute(workbook(line("03/08/2026 10:00:00","MARIA","2","03/08/2026","03/08/2026")),"fake.xlsx",false)
        assertEquals(100.0,store.values.single().score.pct); assertTrue(clean.issues.none { it.message.contains("PREENCHIDO") })
        store.clear()
        importer.execute(workbook(line("03/08/2026 10:00:00","MARIA","1","03/08/2026","03/08/2026",allergy = "NEGA",
            overrides = mapOf(7 to "NÃO PREENCHIDO",8 to "Não preenchido",32 to "Nao informou",33 to "NÃO INFORMOU",42 to ""))),"fake.xlsx",false).let { result ->
            assertTrue(result.issues.none { it.message.contains("Resposta não reconhecida") })
            // A procedência fica no aviso da linha (o modelo não tem campo próprio sem mudar a tela).
            assertTrue(result.issues.any { it.row == 2 && it.message == "Pergunta 2, 2.1, 23, 24 veio NÃO PREENCHIDO na planilha; gravada como NÃO" }, result.issues.toString())
        }
        val saved = store.values.single()
        assertEquals("NÃO",saved.answers["alergia"])
        assertEquals("NÃO",saved.answers["termo_cir"]); assertEquals("NÃO",saved.answers["termo_anest"])
        assertEquals("NÃO",saved.answers["biopsia"]); assertEquals("NÃO",saved.answers["problema_equip"])
        // Conformidade: termo_cir e termo_anest (conf) viram falha; biopsia/problema_equip/alergia são informativas.
        assertEquals(2,saved.score.failures); assertTrue(saved.score.pct!! < 100.0)
        // NEGA (alergia, informativa) sozinha não é falha.
        store.clear()
        importer.execute(workbook(line("03/08/2026 10:00:00","MARIA","3","03/08/2026","03/08/2026",allergy = "NEGA")),"fake.xlsx",false)
        assertEquals("NÃO",store.values.single().answers["alergia"]); assertEquals(0,store.values.single().score.failures)
        store.clear()
        // A segunda coluna 15 com resposta real vence o NÃO PREENCHIDO da primeira.
        importer.execute(workbook(line("03/08/2026 10:00:00","MARIA","4","03/08/2026","03/08/2026",overrides = mapOf(23 to "NÃO PREENCHIDO",24 to "SIM"))),"fake.xlsx",false).let { r ->
            assertTrue(r.issues.none { it.message.contains("veio NÃO PREENCHIDO") })
        }
        assertEquals("SIM",store.values.single().answers["esterilizacao"])
        // Resposta preenchida (NÃO): conta como respondida no momento, igual a uma resposta normal (antes ficava em branco).
        val reference = SurgeryRules.momentState(saved,"signin").done
        store.clear()
        importer.execute(workbook(line("03/08/2026 10:00:00","MARIA","5","03/08/2026","03/08/2026")),"fake.xlsx",false)
        assertEquals(reference,SurgeryRules.momentState(store.values.single(),"signin").done)
        // NEGA fora da pergunta 4 continua sendo resposta desconhecida.
        store.clear()
        val other = importer.execute(workbook(line("03/08/2026 10:00:00","MARIA","1","03/08/2026","03/08/2026",overrides = mapOf(12 to "NEGA"))),"fake.xlsx",false)
        assertTrue(other.issues.any { it.row == 2 && it.message.contains("Resposta não reconhecida") })
        assertFalse("materiais" in store.values.single().answers)
    }
    @Test fun `NAO PREENCHIDO e celula vazia - 2026-10 igual ao antigo, 2026-11 conta a parte`() {
        // 2. Termo cirúrgico = texto NÃO PREENCHIDO; 2.1 Termo anestésico = célula vazia.
        val overrides = mapOf(7 to "NÃO PREENCHIDO",8 to "")
        for (day in listOf("05/10/2026","05/11/2026")) {
            store.clear()
            val result = importer.execute(workbook(line("05/12/2026 10:00:00","MARIA","1",day,day,overrides = overrides)),"fake.xlsx",true)
            val preview = result.issues.filter { it.row == 2 }.map { it.message }
            val saved = run { importer.execute(workbook(line("05/12/2026 10:00:00","MARIA","1",day,day,overrides = overrides)),"fake.xlsx",false); store.values.single() }
            if (day.endsWith("10/2026")) {
                assertEquals("NÃO",saved.answers["termo_cir"]); assertFalse("termo_anest" in saved.answers)
                assertEquals(listOf("Pergunta 2 veio NÃO PREENCHIDO na planilha; gravada como NÃO"),preview)
                assertEquals(1,saved.score.failures)   // vazio fica fora; o texto da planilha é NÃO
            } else {
                assertEquals("NÃO PREENCHIDO",saved.answers["termo_cir"]); assertFalse("termo_anest" in saved.answers)
                assertTrue(preview.any { it.startsWith("Pergunta 2, 2.1") && it.endsWith("veio sem resposta; contado como Não preenchido") },preview.toString())
                assertTrue(preview.none { it.contains("gravada como NÃO") })
                // Contam à parte: termo_cir (texto), termo_anest (vazio) e as 4 assinaturas (colunas do Forms, vazias nesta linha). Acesso, OPME etc. não existem no Forms e ficam fora (decisão A, 14/12).
                assertEquals(6,saved.score.failures); assertTrue(saved.score.pct!! < 100.0)
                assertEquals(SurgeryAnswerKind.UNFILLED,SurgeryRules.kindOf(saved,SurgeryCatalog.questions.first { it.key == "termo_anest" }))
                assertEquals(SurgeryAnswerKind.BLANK,SurgeryRules.kindOf(saved,SurgeryCatalog.questions.first { it.key == "acesso" }))
            }
        }
    }
    @Test fun `2026-11 assinaturas so com NAO PREENCHIDO ficam como Nao preenchido e com funcao real vira NAO`() {
        val nov = { cells: MutableList<String> -> cells.also { it[4] = "05/11/2026"; it[41] = "05/11/2026"; it[44] = "05/11/2026"; it[48] = "05/11/2026" } }
        importer.execute(workbook(nov(signed("NÃO PREENCHIDO"))),"fake.xlsx",false)
        assertEquals(signatureKeys.associateWith { "NÃO PREENCHIDO" },signatures())
        store.clear()
        importer.execute(workbook(nov(signed("NÃO PREENCHIDO","ENFERMEIRO"))),"fake.xlsx",false)
        assertEquals(signatureKeys.associateWith { if (it == "ass_enfermeira") "SIM" else "NÃO" },signatures())
    }
    @Test fun `setor vem de UNIDADE CIRURGICA e unidade de origem de UNIDADE HOSPITALAR`() {
        importer.execute(workbook(a,line("04/09/2026 11:00:00","JOSE","654321","04/09/2026","04/09/2026",unit = "UTI CIRURGICA"),
            line("05/09/2026 11:00:00","JOSE","777","05/09/2026","05/09/2026",unit = "")),"fake.xlsx",false)
        val byRecord = store.values.associateBy { it.record }
        assertEquals("HH" to "1B",byRecord.getValue("123456").let { it.sector to it.unit })
        assertEquals("UTI CIRÚRGICA",byRecord.getValue("654321").unit)
        assertNull(byRecord.getValue("777").unit)
        val rejected = importer.execute(workbook(line("06/09/2026 11:00:00","JOSE","888","06/09/2026","06/09/2026",sector = "1B")),"fake.xlsx",true)
        assertTrue(rejected.issues.any { it.row == 2 && it.message.contains("setor") })
    }
    /** Formulário novo: REGISTRO, nascimento, DATA DO PROCEDIMENTO e DATA DA COLETA vazios; valem as colunas 43 a 49. */
    private fun newLine(stamp: String, collected: String, month: String, record2: String = "", procedure2: String = "", overrides: Map<Int,String> = emptyMap()) =
        line(stamp,"CARLOS ALBERTO","","","", overrides = mapOf(3 to "",41 to "",44 to collected,46 to month,47 to record2,48 to procedure2) + overrides)

    @Test fun `formulario novo e antigo na mesma aba entram pela competencia certa`() {
        val result = importer.execute(workbook(a,
            newLine("02/09/2026 08:00:00","02/09/2026","SETEMBRO","555","02/09/2026"),
            newLine("30/10/2026 08:00:00","03/11/2026","OUTUBRO"),
            newLine("04/11/2026 08:00:00","04/11/2026",""),
            newLine("05/11/2026 08:00:00","05/11/2026","  novembro "),
            newLine("06/09/2026 08:00:00","","SETEMBRO")),"fake.xlsx",false)
        assertEquals(listOf("2026-08" to 1,"2026-09" to 2,"2026-10" to 1,"2026-11" to 2),result.months.map { it.competence to it.created }.filter { it.second > 0 })
        assertEquals(6,store.size)
        assertTrue(result.issues.none { it.message.contains("Sem data válida") || it.message.contains("registro ausente") }, result.issues.toString())
        // sem DATA COLETA o ano vem do carimbo
        assertTrue(store.values.any { it.competence == "2026-09" && it.collectionDate == null })
    }
    @Test fun `formulario novo usa registro 2 e data do procedimento 2, e grava sem data quando faltam`() {
        importer.execute(workbook(newLine("02/09/2026 08:00:00","02/09/2026","SETEMBRO","555","01/09/2026"),
            newLine("03/09/2026 08:00:00","03/09/2026","SETEMBRO","777"),
            newLine("04/09/2026 08:00:00","04/09/2026","SETEMBRO")),"fake.xlsx",false)
        val saved = store.values.toList()
        assertEquals(listOf("555","777",null),saved.map { it.record })
        assertEquals(listOf("2026-09-01",null,null),saved.map { it.procedureDate })
        assertEquals(3,saved.map { it.id }.toSet().size)
    }
    @Test fun `formulario novo reimportar nao duplica, linhas sem registro nao colidem e mes fechado nao entra`() {
        val rows = arrayOf(newLine("02/09/2026 08:00:00","02/09/2026","SETEMBRO"),newLine("02/09/2026 08:00:01","02/09/2026","SETEMBRO"),
            newLine("05/10/2026 08:00:00","05/10/2026","OUTUBRO"))
        assertEquals(3,importer.execute(workbook(*rows),"fake.xlsx",false).months.sumOf { it.created })
        val again = importer.execute(workbook(*rows),"fake.xlsx",false)
        assertEquals(listOf(0,0,3),listOf(again.months.sumOf { it.created },again.months.sumOf { it.updated },again.months.sumOf { it.unchanged }))
        assertEquals(3,store.size)
        store.clear(); closedMonths += "2026-09"
        val closed = importer.execute(workbook(*rows),"fake.xlsx",false)
        assertEquals(1,store.size); assertEquals(2,closed.months.first { it.competence == "2026-09" }.skipped)
        assertTrue(closed.issues.any { it.message.contains("Mês fechado") })
    }
    @Test fun `checklist lancado na tela nunca e sobrescrito`() {
        importer.execute(workbook(a),"fake.xlsx",false)
        val imported = store.values.single()
        store.clear(); store["TELA1"] = imported.copy(id = "TELA1",origin = "sistema",answers = mapOf("alergia" to "SIM"))
        val result = importer.execute(repeatedPatientWorkbook(),"fake.xlsx",false)
        assertEquals(2,result.months.single().skipped)
        assertEquals(1,store.size); assertEquals("SIM",store.getValue("TELA1").answers["alergia"])
        assertTrue(result.issues.any { it.message.contains("lançado na tela") })
    }
    @Test fun `sem a aba o arquivo e recusado e a permissao e exigida`() {
        assertFailsWith<ValidationException> { importer.execute(workbook(a,sheet = "Outra"),"fake.xlsx",true) }
        every { current.require() } returns manager.copy(permissions = emptySet())
        assertFailsWith<AccessDeniedException> { importer.execute(workbook(a),"fake.xlsx",true) }
        every { current.require() } returns manager.copy(permissions = setOf("MONITORING_DISTRIBUTION_MANAGE"))
        assertEquals(1,importer.execute(workbook(a),"fake.xlsx",true).months.size)
    }
}
