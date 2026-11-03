package com.nsp.dashboard.surgery

import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.authorization.AuthenticatedUser
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.shared.domain.AccessDeniedException
import com.nsp.dashboard.shared.domain.ValidationException
import com.nsp.dashboard.surgery.adapter.spreadsheet.PoiSurgeryWorkbookReader
import com.nsp.dashboard.surgery.domain.SurgeryChecklist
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
    private val importer = ImportSurgeryWorkbookUseCase(PoiSurgeryWorkbookReader(),repository,SurgeryAccessPolicy(current),periods,audit,
        Clock.fixed(Instant.parse("2026-11-03T12:00:00Z"),ZoneOffset.UTC))

    private val headers = listOf("Carimbo de data/hora","NOME COMPLETO DO PACIENTE","REGISTRO","DATA DE NASCIMENTO","DATA DO PROCEDIMENTO","UNIDADE CIRURGICA",
        "1. Sua identidade, local da cirurgia e p…","4. Alergia ou reação conhecida","15. Esterilização adequada dos instrumen…","15. Esterilização adequada dos instrumen…",
        "ASSINATURA 1","RESPONSÁVEL PELA COLETA","DATA DA COLETA","UNIDADE HOSPITALAR","COLUNA INVENTADA")
    private fun line(stamp: String, name: String, record: String, procedure: String, collection: String, allergy: String = "NÃO") =
        listOf(stamp,name,record,"01/01/1980",procedure,"1B","SIM",allergy,"SIM","NÃO","Enfermeira Fictícia","Enfermeira Fictícia",collection,"Hospital do Homem","x")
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
    @Test fun `paciente fica so com iniciais e colaboradores mantem o nome`() {
        importer.execute(workbook(a),"fake.xlsx",false)
        val saved = store.values.single()
        assertEquals("MSS",saved.initials)
        assertFalse(saved.toString().contains("SILVA",true)); assertFalse(saved.toString().contains("1980"))
        assertEquals("Enfermeira Fictícia",saved.collaborators["RESPONSAVEL PELA COLETA"])
        assertEquals("Enfermeira Fictícia",saved.collaborators["ASSINATURA 1"])
    }
    @Test fun `mes fechado nao entra e vira aviso com a linha`() {
        closedMonths += "2026-08"
        val result = importer.execute(workbook(a,b),"fake.xlsx",false)
        assertEquals(1,store.size)
        assertEquals(1,result.months.first { it.competence == "2026-08" }.skipped)
        assertTrue(result.issues.any { it.row == 2 && it.message.contains("Mês fechado") })
    }
    @Test fun `coluna desconhecida, segunda coluna 15 e data errada viram avisos`() {
        val result = importer.execute(workbook(line("05/10/2026 09:00:00","ANA SOUZA","111","31/02/2026","05/10/2026")),"fake.xlsx",true)
        assertTrue(result.issues.any { it.row == 1 && it.message.contains("Coluna 15") && it.message.contains("sem pergunta") })
        assertTrue(result.issues.any { it.row == 1 && it.message.contains("pergunta 15") })
        assertTrue(result.issues.any { it.row == 2 && it.message.contains("Data digitada errada na planilha") })
        assertEquals(1,result.months.sumOf { it.created })
    }
    @Test fun `primeira coluna 15 vale e a segunda e ignorada`() {
        importer.execute(workbook(a),"fake.xlsx",false)
        assertEquals("SIM",store.values.single().answers["esterilizacao"])
    }
    @Test fun `checklist lancado na tela nunca e sobrescrito`() {
        importer.execute(workbook(a),"fake.xlsx",false)
        val imported = store.values.single()
        store.clear(); store["TELA1"] = imported.copy(id = "TELA1",origin = "sistema",answers = mapOf("alergia" to "SIM"))
        val result = importer.execute(workbook(a),"fake.xlsx",false)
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
