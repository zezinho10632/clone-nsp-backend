package com.nsp.dashboard.birth

import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.birth.adapter.spreadsheet.PoiBirthWorkbookReader
import com.nsp.dashboard.birth.domain.BirthCatalog
import com.nsp.dashboard.birth.domain.BirthChecklist
import com.nsp.dashboard.birth.usecase.authorization.BirthAccessPolicy
import com.nsp.dashboard.birth.usecase.command.ImportBirthWorkbookUseCase
import com.nsp.dashboard.birth.usecase.port.BirthRepositoryPort
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.authorization.AuthenticatedUser
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.shared.domain.AccessDeniedException
import com.nsp.dashboard.shared.domain.ValidationException
import io.mockk.*
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.junit.jupiter.api.Test
import java.io.ByteArrayOutputStream
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.*

class BirthWorkbookImportTest {
    private var user = AuthenticatedUser(UUID.randomUUID(),"gestora@exemplo.test","Gestora Fictícia",Role.MANAGER,setOf("BIRTH_CENTRAL_VIEW"))
    private val current = mockk<CurrentUserProvider> { every { require() } answers { user } }
    private val store = linkedMapOf<String,BirthChecklist>()
    private val repository = object: BirthRepositoryPort {
        override fun list() = store.values.toList()
        override fun get(id: String) = store[id]
        override fun save(checklist: BirthChecklist) { store[checklist.id] = checklist }
    }
    private val audit = mockk<RegisterAuditEntryUseCase>(relaxed = true)
    private val batches = InMemoryBirthBatches(store)
    private val aliases = InMemoryBirthAliases()
    private val importer = ImportBirthWorkbookUseCase(PoiBirthWorkbookReader(),repository,BirthAccessPolicy(current),audit,
        Clock.fixed(Instant.parse("2026-11-08T12:00:00Z"),ZoneOffset.UTC),
        batches,aliases)

    private fun col(letters: String) = letters.fold(0) { acc,c -> acc * 26 + (c - 'A' + 1) } - 1
    /** Cabeçalhos do Forms (títulos em caixa alta com pontuação, como no formulário); só as respostas das linhas são fictícias. */
    private val headerOverrides = mapOf(
        "P" to "EQUIPAMENTO P/ VIA AÉREA DIFÍCIL DISPONÍVEL?", "Q" to "NECESSITARÁ DE UTI? MATERNA:", "R" to "NECESSITARÁ DE UTI? NEONATAL:",
        "N" to "CATEGORIAIS PROFISSIONAIS PRESENTE EM SALA", "AL" to "FOI CHECADO MEOWS OBSTÉTRICO?", "E" to "PACIENTE COM PULSEIRA DE IDENTIFICAÇÃO?",
        "AN" to "ASSINATURA")
    private var headerChanges = emptyMap<String,String>()
    private var extraHeaders = emptyList<String>()
    private val headers: List<String> get() {
        val cells = MutableList(40) { "" }
        cells[0] = "Carimbo de data/hora"; cells[1] = "Nome completo"; cells[2] = "REGISTRO"; cells[3] = "DATA DO PARTO"
        cells[col("AI")] = "QUANTIFICAÇÃO DE PERDA SANGUÍNEA ML"; cells[col("AJ")] = "QUANTIFICAÇÃO DE PERDA SANGUÍNEA IC"
        BirthCatalog.questions.forEach { cells[col(it.column)] = headerOverrides[it.column] ?: (it.label.uppercase() + "?") }
        headerChanges.forEach { (letter,text) -> cells[col(letter)] = text }
        return cells + extraHeaders
    }
    private val defaults: Map<String,String> = buildMap {
        BirthCatalog.questions.forEach { q -> put(q.column,when (q.type) { "risk" -> "BAIXO RISCO"; "multi" -> ""; else -> "SIM" }) }
        put("N","ENFERMEIRA, OBSTÉTRA"); put("AN","CONDUTOR (TÉCNICO DE ENFERMAGEM), ENFERMEIRA, ANESTESIOLOGISTA, CIRURGIÃO")
        put("AI","250"); put("AJ","1,5")
    }
    private fun line(stamp: String, name: String, record: String, birth: String, vararg overrides: Pair<String,String>): List<String> {
        val cells = MutableList(40) { "" }
        cells[0] = stamp; cells[1] = name; cells[2] = record; cells[3] = birth
        (defaults + overrides.toMap()).forEach { (letter,v) -> cells[col(letter)] = v }
        return cells + extraHeaders.map { "x" }
    }
    private fun workbook(vararg lines: List<String>, sheet: String = "outubro"): ByteArray = XSSFWorkbook().use { book ->
        val s = book.createSheet(sheet)
        (listOf(headers) + lines).forEachIndexed { r,cells -> val row = s.createRow(r); cells.forEachIndexed { c,v -> row.createCell(c).setCellValue(v) } }
        ByteArrayOutputStream().also(book::write).toByteArray()
    }
    private val a = line("05/10/2026 09:00:00","MARIA DA SILVA SANTOS","123456","05/10/2026")
    private val b = line("06/10/2026 10:30:00","JOSE PEREIRA LIMA","654321","06/10/2026")

    @Test fun `ensaio conta novos por mes e nao grava`() {
        val result = importer.execute(workbook(a,b),"fake.xlsx",true)
        assertEquals(listOf("2026-10" to 2),result.months.map { it.competence to it.created })
        assertTrue(store.isEmpty()); verify(exactly = 0) { audit.execute(any()) }
        assertTrue(result.issues.isEmpty(),result.issues.toString())
    }
    @Test fun `paciente fica so com iniciais e nada do nome e gravado`() {
        importer.execute(workbook(a),"fake.xlsx",false)
        val saved = store.values.single()
        assertEquals("MSS",saved.initials)
        assertFalse(saved.toString().contains("SILVA",true)); assertFalse(saved.toString().contains("Maria",true))
        assertEquals("planilha",saved.origin); assertEquals("2026-10",saved.competence); assertEquals("2026-10-05",saved.birthDate)
        assertEquals("05/10/2026 09:00:00",saved.submittedAt); assertEquals("123456",saved.record)
    }
    @Test fun `responsavel e quem carregou e a auditoria registra a carga`() {
        importer.execute(workbook(a),"fake.xlsx",false)
        val saved = store.values.single()
        assertEquals("Gestora Fictícia",saved.responsible); assertEquals("Gestora Fictícia",saved.userName); assertEquals(user.id,saved.userId)
        assertEquals(2,saved.row)
        verify(exactly = 1) { audit.execute(match { it.details.contains("1 novos") }) }
    }
    @Test fun `respostas SIM com detalhe viram SIM sem inventar o detalhe`() {
        importer.execute(workbook(line("05/10/2026 09:00:00","ANA SOUZA","111","05/10/2026","F" to "SIM, QUAL?","H" to "SIM, TEMPO","Y" to "SIM. QUANTIDADE","Z" to "SIM, QUANTIDADE","G" to "Não")),"fake.xlsx",false)
        val saved = store.values.single()
        assertEquals(listOf("SIM","SIM","SIM","SIM","NÃO"),listOf("alergia","jejum","inst_inicial","comp_inicial","adornos").map { saved.answers[it] })
        assertTrue(saved.details.isEmpty())
    }
    @Test fun `NAO PREENCHIDO vira NAO com aviso na linha e celula vazia fica em branco`() {
        val result = importer.execute(workbook(line("05/10/2026 09:00:00","ANA SOUZA","111","05/10/2026","E" to "NÃO PREENCHIDO","G" to "Nao informou","H" to "")),"fake.xlsx",false)
        val saved = store.values.single()
        assertEquals("NÃO",saved.answers["pulseira"]); assertEquals("NÃO",saved.answers["adornos"]); assertNull(saved.answers["jejum"])
        assertTrue(result.issues.any { it.row == 2 && it.message.contains("E, G") && it.message.contains("NÃO PREENCHIDO") })
    }
    @Test fun `texto desconhecido vira aviso e fica em branco`() {
        val result = importer.execute(workbook(line("05/10/2026 09:00:00","ANA SOUZA","111","05/10/2026","E" to "TALVEZ","J" to "RISCO NENHUM")),"fake.xlsx",false)
        val saved = store.values.single()
        assertNull(saved.answers["pulseira"]); assertNull(saved.answers["risco_hpp"])
        assertEquals(2,result.issues.count { it.row == 2 && it.message.contains("Resposta não reconhecida") })
        assertFalse(result.issues.any { it.message.contains("TALVEZ") })
    }
    @Test fun `risco categorias assinaturas e perda de sangue`() {
        importer.execute(workbook(line("05/10/2026 09:00:00","ANA SOUZA","111","05/10/2026","J" to "alto risco","N" to "TÉCNICA DE ENFERMAGEM, Obstétra, NEONATOLOGISTA")),"fake.xlsx",false)
        val saved = store.values.single()
        assertEquals("ALTO RISCO",saved.answers["risco_hpp"])
        assertEquals(listOf("TÉCNICA DE ENFERMAGEM","OBSTETRA","NEONATOLOGISTA"),saved.multi["categorias"])
        assertEquals(listOf("CONDUTOR","ENFERMEIRA","ANESTESIOLOGISTA","CIRURGIÃO"),saved.multi["assinaturas"])
        assertEquals(250.0,saved.bloodLossMl); assertEquals(1.5,saved.bloodLossIc)
    }
    @Test fun `cabecalho desconhecido usa a posicao com aviso agregado e coluna extra e ignorada`() {
        headerChanges = mapOf("V" to "TERMOS QUE O HOSPITAL RENOMEOU"); extraHeaders = listOf("COLUNA INVENTADA")
        val result = importer.execute(workbook(a),"fake.xlsx",false)
        assertEquals("SIM",store.values.single().answers["termos"])
        assertEquals(1,result.issues.count { it.row == 1 && it.message.contains("posição") && it.message.contains("V (") })
        // A coluna extra vai para a pergunta "Qual pergunta é esta?" e não repete como aviso.
        assertEquals(listOf("AO" to "COLUNA INVENTADA"),result.columns.unknown.map { it.letter to it.title })
        assertTrue(result.issues.none { it.message.contains("COLUNA INVENTADA") })
    }
    @Test fun `recarregar nao duplica e mudanca vira atualizacao`() {
        assertEquals(2,importer.execute(workbook(a,b),"fake.xlsx",false).months.sumOf { it.created })
        val again = importer.execute(workbook(a,b),"fake.xlsx",false)
        assertEquals(listOf(0,0,2),listOf(again.months.sumOf { it.created },again.months.sumOf { it.updated },again.months.sumOf { it.unchanged }))
        assertEquals(2,store.size)
        val changed = importer.execute(workbook(line("05/10/2026 09:00:00","MARIA DA SILVA SANTOS","123456","05/10/2026","E" to "NÃO"),b),"fake.xlsx",false)
        assertEquals(listOf(0,1,1),listOf(changed.months.sumOf { it.created },changed.months.sumOf { it.updated },changed.months.sumOf { it.unchanged }))
        assertEquals(2,store.size); assertEquals("NÃO",store.values.first { it.record == "123456" }.answers["pulseira"])
    }
    @Test fun `linha repetida no arquivo nao entra duas vezes`() {
        val result = importer.execute(workbook(a,a),"fake.xlsx",false)
        assertEquals(1,store.size); assertEquals(1,result.months.single().skipped)
        assertTrue(result.issues.any { it.row == 3 && it.message.contains("repetida") })
    }
    @Test fun `checklist lancado na tela nunca e sobrescrito`() {
        val screen = BirthChecklist("Ptela1","2026-10","sistema",birthDate = "2026-10-05",initials = "MSS",record = "123456",
            answers = mapOf("pulseira" to "NÃO"),userId = UUID.randomUUID(),userName = "Outra Pessoa Fictícia")
        store[screen.id] = screen
        val result = importer.execute(workbook(a,b),"fake.xlsx",false)
        assertEquals(screen,store["Ptela1"]); assertEquals(2,store.size)
        assertTrue(result.issues.any { it.row == 2 && it.message.contains("lançado na tela preservado") })
        assertEquals(listOf(1,1),listOf(result.months.single().created,result.months.single().skipped))
    }
    @Test fun `iniciais da tela com pontos ainda protegem o checklist`() {
        val screen = BirthChecklist("Ptela1","2026-10","sistema",birthDate = "2026-10-05",initials = "M.S.S.",record = "123456",
            answers = mapOf("pulseira" to "NÃO"),userId = UUID.randomUUID(),userName = "Outra Pessoa Fictícia")
        store[screen.id] = screen
        val result = importer.execute(workbook(a),"fake.xlsx",false)
        assertEquals(screen,store["Ptela1"]); assertEquals(1,store.size)
        assertTrue(result.issues.any { it.row == 2 && it.message.contains("lançado na tela preservado") })
    }
    @Test fun `mes fechado nao e conferido, igual ao lancamento pela tela, e ensaio e carga concordam`() {
        val rows = arrayOf(a,line("03/11/2026 08:00:00","ANA SOUZA","111","03/11/2026"))
        val dry = importer.execute(workbook(*rows),"fake.xlsx",true)
        assertTrue(store.isEmpty())
        val real = importer.execute(workbook(*rows),"fake.xlsx",false)
        assertEquals(dry,real.copy(batchId = null)); assertEquals(listOf("2026-10","2026-11"),store.values.map { it.competence })
        assertTrue(real.issues.none { it.message.contains("fechado") })
    }
    @Test fun `sem data do parto valida a linha nao entra`() {
        val result = importer.execute(workbook(line("05/10/2026 09:00:00","ANA SOUZA","111","31/02/2026"),line("05/10/2026 09:05:00","ANA SOUZA","112",""),b),"fake.xlsx",false)
        assertEquals(1,store.size)
        assertEquals(listOf(2,3),result.issues.filter { it.message.contains("Sem data do parto válida") }.map { it.row })
    }
    @Test fun `quem so tem a distribuicao carrega e quem nao tem nada e recusado`() {
        user = user.copy(permissions = setOf("MONITORING_DISTRIBUTION_MANAGE"))
        assertEquals(1,importer.execute(workbook(a),"fake.xlsx",false).months.single().created)
        user = user.copy(permissions = setOf("BIRTH_CHECKLIST"))
        assertFailsWith<AccessDeniedException> { importer.execute(workbook(a),"fake.xlsx",true) }
    }
    @Test fun `planilha de outro formulario e recusada`() {
        val other = XSSFWorkbook().use { book ->
            book.createSheet("x").createRow(0).also { it.createCell(0).setCellValue("Carimbo de data/hora"); it.createCell(1).setCellValue("OUTRA COISA") }
            ByteArrayOutputStream().also(book::write).toByteArray()
        }
        assertFailsWith<ValidationException> { importer.execute(other,"fake.xlsx",true) }
        assertFailsWith<ValidationException> { importer.execute(byteArrayOf(1,2,3),"fake.xlsx",true) }
    }
}
