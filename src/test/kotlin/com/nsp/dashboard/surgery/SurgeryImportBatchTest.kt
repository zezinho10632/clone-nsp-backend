package com.nsp.dashboard.surgery

import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.authorization.AuthenticatedUser
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.shared.domain.AccessDeniedException
import com.nsp.dashboard.shared.domain.ConflictException
import com.nsp.dashboard.shared.domain.ValidationException
import com.nsp.dashboard.surgery.adapter.spreadsheet.PoiSurgeryWorkbookReader
import com.nsp.dashboard.surgery.adapter.rest.SurgeryImportMapper
import com.nsp.dashboard.surgery.domain.*
import com.nsp.dashboard.surgery.usecase.authorization.SurgeryAccessPolicy
import com.nsp.dashboard.surgery.usecase.command.*
import com.nsp.dashboard.surgery.usecase.port.SurgeryImportPeriodPort
import com.nsp.dashboard.surgery.usecase.port.SurgeryRepositoryPort
import com.nsp.dashboard.surgery.usecase.query.CheckSurgeryMonthDeletionQuery
import com.nsp.dashboard.surgery.usecase.query.ListSurgeryImportBatchesQuery
import io.mockk.*
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.junit.jupiter.api.Test
import java.io.ByteArrayOutputStream
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.*

/** Desfazer carga, recarga que mantém correção da tela, ensinar coluna e apagar mês (V36). Dados fictícios. */
class SurgeryImportBatchTest {
    private var user = AuthenticatedUser(UUID.randomUUID(),"gestora@exemplo.test","Gestora Fictícia",Role.MANAGER,setOf("SURGERY_CENTRAL_VIEW","SURGERY_CHECKLIST"))
    private val current = mockk<CurrentUserProvider> { every { require() } answers { user } }
    private val access = SurgeryAccessPolicy(current)
    private val store = linkedMapOf<String,SurgeryChecklist>()
    private val repository = object: SurgeryRepositoryPort {
        override fun list() = store.values.toList()
        override fun get(id: String) = store[id]
        override fun save(checklist: SurgeryChecklist) { store[checklist.id] = checklist }
    }
    private val closedMonths = mutableSetOf<String>()
    private val periods = object: SurgeryImportPeriodPort { override fun closed(sector: String, competence: String, lock: Boolean) = competence in closedMonths }
    private val audits = mutableListOf<RegisterAuditEntryInput>()
    private val audit = mockk<RegisterAuditEntryUseCase> { every { execute(capture(audits)) } returns mockk() }
    private var now = Instant.parse("2026-11-23T12:00:00Z")
    private val clock = object: Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId?) = this
        override fun instant() = now
    }
    private val batches = InMemorySurgeryBatches(store)
    private val aliases = InMemorySurgeryAliases()
    private val importer = ImportSurgeryWorkbookUseCase(PoiSurgeryWorkbookReader(),repository,access,periods,audit,clock,batches,aliases)
    private val undo = UndoSurgeryImportBatchUseCase(batches,repository,periods,access,audit,clock)
    private val save = SaveSurgeryChecklistUseCase(repository,access,audit,clock)

    private val baseHeaders = listOf("Carimbo de data/hora","NOME COMPLETO DO PACIENTE","REGISTRO","DATA DO PROCEDIMENTO","UNIDADE CIRURGICA","UNIDADE HOSPITALAR",
        "DATA DA COLETA","2. Termo de consentimento cirúrgico no prontuário","4. Alergia/reação conhecida")
    private fun line(stamp: String, record: String, day: String, allergy: String = "NÃO", vararg extra: String) =
        listOf(stamp,"MARIA DA SILVA",record,day,"HOSPITAL DO HOMEM","1B",day,"SIM",allergy) + extra
    private fun workbook(lines: List<List<String>>, extra: List<String> = emptyList()): ByteArray = XSSFWorkbook().use { book ->
        val s = book.createSheet("Respostas ao formulário 1")
        (listOf(baseHeaders + extra) + lines).forEachIndexed { r,cells -> val row = s.createRow(r); cells.forEachIndexed { c,v -> row.createCell(c).setCellValue(v) } }
        ByteArrayOutputStream().also(book::write).toByteArray()
    }
    private val a = line("03/10/2026 10:00:00","123456","03/10/2026")
    private val b = line("04/10/2026 11:00:00","654321","04/10/2026")

    @Test fun `ensaio nao cria lote e carga cria lote com contagens, meses e quem carregou`() {
        val preview = importer.execute(workbook(listOf(a,b)),"outubro.xlsx",true)
        assertNull(preview.batchId); assertTrue(batches.batches.isEmpty())
        val load = importer.execute(workbook(listOf(a,b)),"outubro.xlsx",false)
        val batch = batches.batches.getValue(load.batchId!!)
        assertEquals(listOf("outubro.xlsx",2,0,0,0,user.name),listOf(batch.fileName,batch.created,batch.updated,batch.unchanged,batch.skipped,batch.loadedByName))
        assertEquals(listOf("2026-10"),batch.months.map { it.competence })
        assertTrue(audits.last().details.contains("(lote ${batch.id})"))
        assertEquals(listOf(batch.id),ListSurgeryImportBatchesQuery(batches,access).execute().map { it.id })
    }

    @Test fun `desfazer apaga os criados, volta os atualizados e deixa os corrigidos depois`() {
        val first = importer.execute(workbook(listOf(a,b)),"1.xlsx",false).batchId!!
        val before = store.toMap()
        now = now.plusSeconds(60)
        // Segunda carga: a muda (atualizado), b igual, c novo.
        val c = line("05/10/2026 12:00:00","777777","05/10/2026")
        val second = importer.execute(workbook(listOf(line("03/10/2026 10:00:00","123456","03/10/2026","SIM"),b,c)),"2.xlsx",false).batchId!!
        assertEquals(listOf(1,1,1),batches.batches.getValue(second).let { listOf(it.created,it.updated,it.unchanged) })
        val check = undo.execute(second,dry = true)
        assertEquals(listOf(1,1,0,0),listOf(check.deleted,check.restored,check.kept,check.gone))
        assertEquals(3,store.size); assertFalse(check.executed)
        val done = undo.execute(second,dry = false)
        assertTrue(done.executed); assertNotNull(done.batch.undoneAt)
        assertEquals(before,store)
        assertTrue(audits.last().details.startsWith("Desfez a carga $second (2.xlsx): 1 apagados, 1 voltaram ao que eram"))
        assertFalse(audits.last().details.contains("123456"))
        // Já desfeito: recusa no ensaio e na execução.
        assertFailsWith<ConflictException> { undo.execute(second,dry = true) }
        assertFailsWith<ConflictException> { undo.execute(second,dry = false) }
        // O primeiro lote ainda pode ser desfeito (o desfazer do segundo devolveu o updated_at do primeiro).
        assertEquals(2,undo.execute(first,dry = false).deleted)
        assertTrue(store.isEmpty())
    }

    @Test fun `ensaio da carga e do desfazer mostram o antes e depois sem nome, registro nem auditoria`() {
        importer.execute(workbook(listOf(a,b)),"1.xlsx",false)
        now = now.plusSeconds(60)
        val file = workbook(listOf(line("03/10/2026 10:00:00","123456","03/10/2026","SIM"),b,line("05/10/2026 12:00:00","777777","05/10/2026")))
        val preview = importer.execute(file,"2.xlsx",true)
        val today = store.values.first { it.record == "123456" }
        assertEquals(1,preview.changes.total); assertFalse(preview.changes.truncated)
        val changed = preview.changes.items.single()
        // Identificação pelo que está gravado hoje; a linha é a da planilha que está sendo carregada.
        assertEquals(listOf(today.initials,"2026-10-03","HH","Hospital do Homem","1B",2),changed.ref.let { listOf(it.initials,it.date,it.sector,it.sectorLabel,it.unit,it.row) })
        assertEquals(listOf(listOf("alergia","4","Sign in","Alergia ou reação conhecida","Não","Sim",false)),
            changed.fields.map { listOf(it.key,it.number,it.group,it.label,it.before,it.after,it.textHidden) })
        val body = SurgeryImportMapper.result(preview).toString()
        assertFalse(body.contains("MARIA")); assertFalse(body.contains("123456"))
        // Na gravação a mesma lista vem junto; desfazer mostra o caminho de volta e quem será apagado.
        val second = importer.execute(file,"2.xlsx",false)
        assertEquals(preview.changes,second.changes)
        val logged = audits.size
        val check = undo.execute(second.batchId!!,dry = true)
        assertEquals(listOf("alergia" to ("Sim" to "Não")),check.restoredChanges.items.single().fields.map { it.key to (it.before to it.after) })
        assertEquals(listOf(1,1),listOf(check.restoredChanges.total,check.deletedItems.total))
        assertEquals("2026-10-05",check.deletedItems.items.single().date)
        val undoBody = SurgeryImportMapper.undo(check)
        assertEquals(1,undoBody.restoredChanges.items.size); assertEquals(1,undoBody.deletedItems.items.size)
        assertFalse(undoBody.toString().contains("777777"))
        assertEquals(logged,audits.size)
        undo.execute(second.batchId!!,dry = false)
        assertFalse(audits.last().details.contains("Alergia")); assertFalse(audits.last().details.contains(today.initials!!))
    }

    @Test fun `desfazer deixa como esta o que mudou depois, o mes fechado e conta o que ja nao existe`() {
        val batch = importer.execute(workbook(listOf(a,b,line("05/11/2026 12:00:00","777777","05/11/2026"))),"1.xlsx",false).batchId!!
        val (ia,ib) = store.values.filter { it.competence == "2026-10" }.sortedBy { it.record }
        // ia corrigido na tela, ib some (mês apagado), novembro fechado.
        now = now.plusSeconds(60)
        save.execute(ia.id,SurgeryInput("HH","1B","2026-10-03",initials = ia.initials,record = ia.record,answers = ia.answers + ("alergia" to "SIM")))
        store.remove(ib.id)
        closedMonths += "2026-11"
        val plan = undo.execute(batch,dry = false)
        assertEquals(listOf(0,0,1,1,1),listOf(plan.deleted,plan.restored,plan.keptChangedLater,plan.keptClosedMonth,plan.gone))
        assertEquals(2,plan.kept)
        assertEquals(listOf("2026-10" to listOf(0,0,1,1),"2026-11" to listOf(0,0,1,0)),plan.months.map { it.competence to listOf(it.deleted,it.restored,it.kept,it.gone) })
        assertEquals(2,store.size)
    }

    @Test fun `desfazer com mais de 50 criados lista os 50 primeiros por data`() {
        // 60 linhas fictícias, uma por dia, entregues de trás para frente; os ids do lote não seguem a data.
        val lines = (1..60).map { n -> val day = "%02d/%02d/2026".format((n - 1) % 30 + 1,if (n <= 30) 9 else 10); line("$day 10:00:00","9%05d".format(n),day) }
        val batch = importer.execute(workbook(lines.reversed()),"muitos.xlsx",false).batchId!!
        val check = undo.execute(batch,dry = true)
        assertEquals(listOf(60,50,true),check.deletedItems.let { listOf(it.total,it.items.size,it.truncated) })
        val dates = store.values.map { it.procedureDate!! }.sorted()
        assertEquals(dates.take(50),check.deletedItems.items.map { it.date })
    }

    @Test fun `recarga mantem o checklist da planilha corrigido na tela`() {
        importer.execute(workbook(listOf(a)),"1.xlsx",false)
        val loaded = store.values.single()
        assertNull(loaded.screenEditedAt)
        now = now.plusSeconds(60)
        val fixed = save.execute(loaded.id,SurgeryInput("HH","1B","2026-10-03",initials = loaded.initials,record = loaded.record,answers = loaded.answers + ("alergia" to "SIM")))
        assertEquals("planilha",fixed.origin); assertEquals(now,fixed.screenEditedAt)
        val again = importer.execute(workbook(listOf(a)),"1.xlsx",false)
        assertEquals(listOf(0,0,0,1),again.months.single().let { listOf(it.created,it.updated,it.unchanged,it.skipped) })
        assertTrue(again.issues.any { it.message == "Checklist corrigido na tela depois da carga; mantido como está." })
        assertEquals("SIM",store.getValue(loaded.id).answers["alergia"])
    }

    @Test fun `coluna desconhecida lista exemplos so de respostas, ensinar grava e a proxima carga aplica`() {
        val extra = listOf("27. Acesso venoso pérvio","OBSERVAÇÃO")
        val rows = listOf(line("03/10/2026 10:00:00","123456","03/10/2026","NÃO","SIM","paciente JOSE"),
            line("04/10/2026 11:00:00","654321","04/10/2026","NÃO","NÃO PREENCHIDO",""))
        val preview = importer.execute(workbook(rows,extra),"1.xlsx",true)
        assertTrue(preview.columns.canTeach)
        val (acesso,obs) = preview.columns.unknown
        assertEquals(listOf("J","27 ACESSO VENOSO PERVIO",listOf("SIM","NÃO PREENCHIDO"),false,2),listOf(acesso.letter,acesso.key,acesso.examples,acesso.otherValues,acesso.filled))
        assertEquals(listOf(emptyList<String>(),true),listOf(obs.examples,obs.otherValues))
        assertFalse(preview.toString().contains("JOSE"))
        assertTrue(preview.columns.pending.any { it.key == "acesso" && it.number == null && !it.expected })
        assertTrue(preview.columns.pending.any { it.key == "nome" && it.number == "1" && it.expected })
        assertTrue(preview.columns.pending.none { it.key == "termo_cir" || it.key.startsWith("ass_") })
        // Ensaio com a escolha: aplica, mas não grava.
        val choice = mapOf("27. Acesso venoso pérvio" to "acesso","OBSERVACAO" to "ignore")
        val check = importer.execute(workbook(rows,extra),"1.xlsx",true,columns = choice)
        assertTrue(check.columns.unknown.isEmpty()); assertTrue(aliases.aliases.isEmpty())
        assertEquals(listOf("acesso" to true,"ignore" to true),check.columns.taught.map { it.target to it.explicit })
        assertTrue(check.issues.none { it.message.contains("fica de fora") || it.message.contains("ACESSO") })
        importer.execute(workbook(rows,extra),"1.xlsx",false,columns = choice)
        assertEquals("SIM",store.values.first { it.record == "123456" }.answers["acesso"])
        assertEquals("NÃO",store.values.first { it.record == "654321" }.answers["acesso"])
        assertEquals(setOf("27 ACESSO VENOSO PERVIO","OBSERVACAO"),aliases.aliases.keys)
        assertTrue(audits.last().details.contains("2 colunas ensinadas"))
        // Próxima carga, sem escolha: os apelidos lembrados valem e aparecem com a data.
        val next = importer.execute(workbook(rows,extra),"1.xlsx",true)
        assertEquals(listOf(false,false),next.columns.taught.map { it.explicit })
        assertEquals(listOf(now,now),next.columns.taught.map { it.taughtAt })
        assertTrue(next.columns.unknown.isEmpty())
        assertTrue(next.issues.none { it.message.contains("fica de fora") || it.message.contains("ACESSO") })
        assertTrue(next.columns.pending.none { it.key == "acesso" })
        // Esquecer: volta a ser desconhecida.
        ForgetSurgeryColumnAliasUseCase(aliases,access,audit).execute("27 ACESSO VENOSO PERVIO")
        assertEquals(listOf("27 ACESSO VENOSO PERVIO"),importer.execute(workbook(rows,extra),"1.xlsx",true).columns.unknown.map { it.key })
        assertFalse(audits.last().details.contains("123456"))
    }

    @Test fun `uma pergunta nao recebe duas colunas`() {
        val extra = listOf("NOVA A","NOVA B")
        val rows = listOf(line("03/10/2026 10:00:00","123456","03/10/2026","NÃO","SIM","SIM"))
        assertFailsWith<ValidationException> { importer.execute(workbook(rows,extra),"1.xlsx",true,columns = mapOf("NOVA A" to "acesso","NOVA B" to "acesso")) }
        // Pergunta já reconhecida pelo número (2. Termo...) não recebe outra coluna escolhida agora.
        assertFailsWith<ValidationException> { importer.execute(workbook(rows,extra),"1.xlsx",true,columns = mapOf("NOVA A" to "termo_cir")) }
        assertFailsWith<ValidationException> { importer.execute(workbook(rows,extra),"1.xlsx",true,columns = mapOf("NOVA A" to "nao_existe")) }
        // Apelido lembrado conflita com o reconhecido: vale o apelido e a outra coluna fica de fora com aviso.
        aliases.save(SurgeryColumnAlias("NOVA A","termo_cir","NOVA A",user.id,user.name,now))
        val read = importer.execute(workbook(rows.map { it.toMutableList().also { r -> r[7] = "NÃO" } },extra),"1.xlsx",true)
        assertTrue(read.issues.any { it.message.contains("já recebe a coluna J, ensinada antes") })
        assertTrue(read.columns.unknown.any { it.letter == "H" })
        importer.execute(workbook(rows.map { it.toMutableList().also { r -> r[7] = "NÃO" } },extra),"1.xlsx",false)
        assertEquals("SIM",store.values.single().answers["termo_cir"])
    }

    @Test fun `planilha anual nao aceita ensinar coluna`() {
        val book = XSSFWorkbook().use { wb -> val s = wb.createSheet("OUT 2026"); s.createRow(0); val h = s.createRow(1)
            listOf("REGISTRO","DATA DO PROCEDIMENTO","SETOR","NOME DO PACIENTE").forEachIndexed { i,v -> h.createCell(i).setCellValue(v) }
            ByteArrayOutputStream().also(wb::write).toByteArray() }
        assertFailsWith<ValidationException> { importer.execute(book,"anual.xlsx",true,columns = mapOf("X" to "acesso")) }
        assertFalse(importer.execute(book,"anual.xlsx",true).columns.canTeach)
    }

    @Test fun `apagar mes exige confirmacao, guarda copia e conta como a Central por setor`() {
        val deletions = InMemorySurgeryMonthDeletions(store)
        val admin = AuthenticatedUser(UUID.randomUUID(),"admin@exemplo.test","Admin Fictício",Role.ADMIN,setOf("SURGERY_MONTH_DELETE","SURGERY_CENTRAL_VIEW"))
        listOf(SurgeryChecklist("H1","2026-10","planilha","HH"),SurgeryChecklist("H2","2026-10","sistema","HH"),SurgeryChecklist("C1","2026-10","planilha","CC"),
            SurgeryChecklist("H3","2026-09","planilha","HH")).forEach { store[it.id] = it }
        val delete = DeleteSurgeryMonthUseCase(repository,deletions,access,audit,clock)
        val check = CheckSurgeryMonthDeletionQuery(repository,access)
        assertFailsWith<AccessDeniedException> { check.execute("2026-10","HH") }
        assertFailsWith<AccessDeniedException> { delete.execute("2026-10","HH","2026-10") }
        user = admin
        assertEquals(listOf(2,1,1,2,0),check.execute("2026-10","HH").let { listOf(it.total,it.fromSheet,it.fromScreen,it.hh,it.cc) })
        assertEquals(3,check.execute("2026-10",null).total)
        assertEquals("outubro de 2026",SurgeryImportMapper.monthCheck(check.execute("2026-10","HH")).confirm)
        assertFailsWith<ValidationException> { delete.execute("2026-10","HH","2026-11") }
        assertFailsWith<ValidationException> { delete.execute("2026-10","HH","setembro de 2026") }
        assertFailsWith<ValidationException> { delete.execute("2026-10","HH",null) }
        assertFailsWith<ValidationException> { delete.execute("10/2026","HH","10/2026") }
        assertEquals(4,store.size)
        val done = delete.execute("2026-10","HH","OUTUBRO DE 2026")
        assertEquals(2,done.deleted)
        assertEquals(setOf("C1","H3"),store.keys)
        assertEquals(listOf("H1","H2"),deletions.copies.single().second.map { it.id })
        assertEquals(listOf("2026-10","HH",admin.name),deletions.copies.single().first.let { listOf(it.competence,it.sector,it.deletedByName) })
        assertTrue(audits.last().details.startsWith("Apagou o mês 2026-10 (Hospital do Homem): 2 checklists (1 da planilha, 1 da tela)"))
        assertEquals("Hospital do Homem",audits.last().sectorName)
    }

    @Test fun `lote de mes apagado conta como ja nao existe no desfazer`() {
        val batch = importer.execute(workbook(listOf(a,b)),"1.xlsx",false).batchId!!
        user = AuthenticatedUser(UUID.randomUUID(),"admin@exemplo.test","Admin Fictício",Role.ADMIN,setOf("SURGERY_MONTH_DELETE","SURGERY_CENTRAL_VIEW"))
        DeleteSurgeryMonthUseCase(repository,InMemorySurgeryMonthDeletions(store),access,audit,clock).execute("2026-10",null,"2026-10")
        val plan = undo.execute(batch,dry = false)
        assertEquals(listOf(0,0,0,2),listOf(plan.deleted,plan.restored,plan.kept,plan.gone))
    }

    @Test fun `desfazer e listar exigem a permissao de carregar`() {
        val batch = importer.execute(workbook(listOf(a)),"1.xlsx",false).batchId!!
        user = AuthenticatedUser(UUID.randomUUID(),"colab@exemplo.test","Colaboradora Fictícia",Role.COLLABORATOR,setOf("SURGERY_CHECKLIST"))
        assertFailsWith<AccessDeniedException> { undo.execute(batch,dry = true) }
        assertFailsWith<AccessDeniedException> { ListSurgeryImportBatchesQuery(batches,access).execute() }
        assertFailsWith<AccessDeniedException> { ForgetSurgeryColumnAliasUseCase(aliases,access,audit).execute("X") }
        // A conta do assistente (Distribuição) carrega e desfaz.
        user = AuthenticatedUser(UUID.randomUUID(),"bot@exemplo.test","Assistente Fictício",Role.COLLABORATOR,setOf("MONITORING_DISTRIBUTION_MANAGE"))
        assertEquals(1,undo.execute(batch,dry = false).deleted)
    }
}
