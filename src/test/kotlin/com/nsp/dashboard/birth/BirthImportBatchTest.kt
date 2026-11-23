package com.nsp.dashboard.birth

import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.birth.adapter.spreadsheet.PoiBirthWorkbookReader
import com.nsp.dashboard.birth.adapter.rest.BirthImportMapper
import com.nsp.dashboard.birth.domain.*
import com.nsp.dashboard.birth.usecase.authorization.BirthAccessPolicy
import com.nsp.dashboard.birth.usecase.command.*
import com.nsp.dashboard.birth.usecase.port.BirthRepositoryPort
import com.nsp.dashboard.birth.usecase.query.CheckBirthMonthDeletionQuery
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.authorization.AuthenticatedUser
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.shared.domain.AccessDeniedException
import com.nsp.dashboard.shared.domain.ConflictException
import com.nsp.dashboard.shared.domain.ValidationException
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

/** Desfazer carga, recarga que mantém correção da tela, ensinar coluna e apagar mês do Parto Seguro (V36). Dados fictícios. */
class BirthImportBatchTest {
    private var user = AuthenticatedUser(UUID.randomUUID(),"gestora@exemplo.test","Gestora Fictícia",Role.MANAGER,setOf("BIRTH_CENTRAL_VIEW","BIRTH_CHECKLIST"))
    private val current = mockk<CurrentUserProvider> { every { require() } answers { user } }
    private val access = BirthAccessPolicy(current)
    private val store = linkedMapOf<String,BirthChecklist>()
    private val repository = object: BirthRepositoryPort {
        override fun list() = store.values.toList()
        override fun get(id: String) = store[id]
        override fun save(checklist: BirthChecklist) { store[checklist.id] = checklist }
    }
    private val audits = mutableListOf<RegisterAuditEntryInput>()
    private val audit = mockk<RegisterAuditEntryUseCase> { every { execute(capture(audits)) } returns mockk() }
    private var now = Instant.parse("2026-11-23T12:00:00Z")
    private val clock = object: Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId?) = this
        override fun instant() = now
    }
    private val batches = InMemoryBirthBatches(store)
    private val aliases = InMemoryBirthAliases()
    private val importer = ImportBirthWorkbookUseCase(PoiBirthWorkbookReader(),repository,access,audit,clock,batches,aliases)
    private val undo = UndoBirthImportBatchUseCase(batches,repository,access,audit,clock)
    private val save = SaveBirthChecklistUseCase(repository,access,audit,clock)

    private fun col(letters: String) = letters.fold(0) { acc,c -> acc * 26 + (c - 'A' + 1) } - 1
    private var headerChanges = emptyMap<String,String>()
    private var extraHeaders = emptyList<String>()
    private val headers: List<String> get() {
        val cells = MutableList(40) { "" }
        cells[0] = "Carimbo de data/hora"; cells[1] = "Nome completo"; cells[2] = "REGISTRO"; cells[3] = "DATA DO PARTO"
        cells[col("AI")] = "QUANTIFICAÇÃO DE PERDA SANGUÍNEA ML"; cells[col("AJ")] = "QUANTIFICAÇÃO DE PERDA SANGUÍNEA IC"
        BirthCatalog.questions.forEach { cells[col(it.column)] = it.label.uppercase() + "?" }
        headerChanges.forEach { (letter,text) -> cells[col(letter)] = text }
        return cells + extraHeaders
    }
    private fun line(stamp: String, record: String, birth: String, overrides: Map<String,String> = emptyMap(), extra: List<String> = emptyList()): List<String> {
        val cells = MutableList(40) { "" }
        cells[0] = stamp; cells[1] = "MARIA DA SILVA"; cells[2] = record; cells[3] = birth
        BirthCatalog.questions.forEach { q -> cells[col(q.column)] = when (q.type) { "risk" -> "BAIXO RISCO"; "multi" -> ""; else -> "SIM" } }
        overrides.forEach { (letter,v) -> cells[col(letter)] = v }
        return cells + extra
    }
    private fun workbook(vararg lines: List<String>): ByteArray = XSSFWorkbook().use { book ->
        val s = book.createSheet("outubro")
        (listOf(headers) + lines).forEachIndexed { r,cells -> val row = s.createRow(r); cells.forEachIndexed { c,v -> row.createCell(c).setCellValue(v) } }
        ByteArrayOutputStream().also(book::write).toByteArray()
    }
    private val a = line("05/10/2026 09:00:00","123456","05/10/2026")
    private val b = line("06/10/2026 10:30:00","654321","06/10/2026")

    @Test fun `desfazer apaga os criados, volta os atualizados, deixa os mudados depois e recusa o ja desfeito`() {
        val first = importer.execute(workbook(a,b),"1.xlsx",false).batchId!!
        assertEquals(2,batches.batches.getValue(first).created)
        val before = store.toMap()
        now = now.plusSeconds(60)
        val c = line("07/10/2026 08:00:00","777777","07/10/2026")
        val second = importer.execute(workbook(line("05/10/2026 09:00:00","123456","05/10/2026",mapOf("G" to "NÃO")),b,c),"2.xlsx",false).batchId!!
        assertEquals(listOf(1,1,0,0),undo.execute(second,dry = true).let { listOf(it.deleted,it.restored,it.kept,it.gone) })
        assertEquals(3,store.size)
        undo.execute(second,dry = false)
        assertEquals(before,store)
        assertTrue(audits.last().details.startsWith("Desfez a carga $second (2.xlsx): 1 apagados, 1 voltaram ao que eram"))
        assertFailsWith<ConflictException> { undo.execute(second,dry = true) }
        // Primeiro lote: a corrigido na tela (fica), b apagado por fora (já não existe).
        now = now.plusSeconds(60)
        val ia = store.values.first { it.record == "123456" }
        save.execute(ia.id,BirthInput("2026-10-05",initials = ia.initials,record = ia.record,answers = ia.answers + ("jejum" to "NÃO")))
        store.remove(store.values.first { it.record == "654321" }.id)
        val plan = undo.execute(first,dry = false)
        assertEquals(listOf(0,0,1,1),listOf(plan.deleted,plan.restored,plan.kept,plan.gone))
        assertEquals(listOf("2026-10" to listOf(0,0,1,1)),plan.months.map { it.competence to listOf(it.deleted,it.restored,it.kept,it.gone) })
    }

    @Test fun `ensaio da carga e do desfazer mostram o antes e depois sem nome nem registro`() {
        importer.execute(workbook(a,b),"1.xlsx",false)
        now = now.plusSeconds(60)
        val file = workbook(line("05/10/2026 09:00:00","123456","05/10/2026",mapOf("G" to "NÃO")),b,line("07/10/2026 08:00:00","777777","07/10/2026"))
        val preview = importer.execute(file,"2.xlsx",true)
        val today = store.values.first { it.record == "123456" }
        assertEquals(1,preview.changes.total)
        val changed = preview.changes.items.single()
        assertEquals(listOf(today.initials,"2026-10-05",null,null,2),changed.ref.let { listOf(it.initials,it.date,it.sector,it.unit,it.row) })
        assertEquals(listOf(listOf("adornos",null,"Sign in","Retirado próteses e adornos","Sim","Não",false)),
            changed.fields.map { listOf(it.key,it.number,it.group,it.label,it.before,it.after,it.textHidden) })
        val body = BirthImportMapper.result(preview).toString()
        assertFalse(body.contains("MARIA")); assertFalse(body.contains("123456"))
        val second = importer.execute(file,"2.xlsx",false).batchId!!
        val logged = audits.size
        val check = undo.execute(second,dry = true)
        assertEquals(listOf("adornos" to ("Não" to "Sim")),check.restoredChanges.items.single().fields.map { it.key to (it.before to it.after) })
        assertEquals("2026-10-07",check.deletedItems.items.single().date)
        assertEquals(listOf(1,1),BirthImportMapper.undo(check).let { listOf(it.restoredChanges.total,it.deletedItems.total) })
        assertEquals(logged,audits.size)
    }

    @Test fun `desfazer com mais de 50 criados lista os 50 primeiros por data`() {
        val lines = (1..60).map { n -> val day = "%02d/%02d/2026".format((n - 1) % 30 + 1,if (n <= 30) 9 else 10); line("$day 09:00:00","9%05d".format(n),day) }
        val batch = importer.execute(workbook(*lines.reversed().toTypedArray()),"muitos.xlsx",false).batchId!!
        val check = undo.execute(batch,dry = true)
        assertEquals(listOf(60,50,true),check.deletedItems.let { listOf(it.total,it.items.size,it.truncated) })
        val dates = store.values.map { it.birthDate!! }.sorted()
        assertEquals(dates.take(50),check.deletedItems.items.map { it.date })
    }

    @Test fun `recarga mantem o checklist corrigido na tela e nao zera os detalhes`() {
        importer.execute(workbook(a),"1.xlsx",false)
        val loaded = store.values.single()
        now = now.plusSeconds(60)
        val fixed = save.execute(loaded.id,BirthInput("2026-10-05",initials = loaded.initials,record = loaded.record,answers = loaded.answers,
            details = mapOf("jejum" to "8 horas")))
        assertEquals(mapOf("jejum" to "8 horas"),fixed.details); assertEquals(now,fixed.screenEditedAt)
        val again = importer.execute(workbook(line("05/10/2026 09:00:00","123456","05/10/2026",mapOf("G" to "NÃO"))),"1.xlsx",false)
        assertEquals(listOf(0,0,0,1),again.months.single().let { listOf(it.created,it.updated,it.unchanged,it.skipped) })
        assertTrue(again.issues.any { it.message == "Checklist corrigido na tela depois da carga; mantido como está." })
        assertEquals(mapOf("jejum" to "8 horas"),store.getValue(loaded.id).details)
        assertEquals("SIM",store.getValue(loaded.id).answers["adornos"])
    }

    @Test fun `ensinar coluna aplica a escolha, lembra, ignora e nunca mostra conteudo que nao e resposta`() {
        // O Forms mudou: a pergunta do jejum saiu da coluna H e veio no fim com outro título.
        headerChanges = mapOf("H" to ""); extraHeaders = listOf("TEMPO DE JEJUM OK?","OBSERVAÇÕES DA EQUIPE")
        val rows = arrayOf(line("05/10/2026 09:00:00","123456","05/10/2026",mapOf("H" to ""),listOf("SIM, QUAL? 8 horas","Paciente Maria muito ansiosa")),
            line("06/10/2026 10:30:00","654321","06/10/2026",mapOf("H" to ""),listOf("NÃO","ALTO RISCO")))
        val preview = importer.execute(workbook(*rows),"1.xlsx",true)
        val (jejum,obs) = preview.columns.unknown
        assertEquals(listOf("AO","TEMPO DE JEJUM OK",listOf("SIM","NÃO"),false),listOf(jejum.letter,jejum.key,jejum.examples,jejum.otherValues))
        assertEquals(listOf(listOf("ALTO RISCO"),true),listOf(obs.examples,obs.otherValues))
        assertFalse(preview.toString().contains("ansiosa")); assertFalse(preview.toString().contains("8 horas"))
        assertTrue(preview.issues.any { it.message.contains("usou a posição da coluna: H") })
        // Duas colunas para a mesma pergunta: recusa.
        assertFailsWith<ValidationException> { importer.execute(workbook(*rows),"1.xlsx",true,mapOf("TEMPO DE JEJUM OK?" to "jejum","OBSERVACOES DA EQUIPE" to "jejum")) }
        // Pergunta já reconhecida pelo texto: recusa.
        assertFailsWith<ValidationException> { importer.execute(workbook(*rows),"1.xlsx",true,mapOf("TEMPO DE JEJUM OK?" to "adornos")) }
        val choice = mapOf("TEMPO DE JEJUM OK?" to "jejum","OBSERVACOES DA EQUIPE" to "IGNORE")
        importer.execute(workbook(*rows),"1.xlsx",false,choice)
        assertEquals(listOf("SIM","NÃO"),store.values.sortedBy { it.record }.map { it.answers["jejum"] })
        assertEquals(setOf("TEMPO DE JEJUM OK","OBSERVACOES DA EQUIPE"),aliases.aliases.keys)
        val next = importer.execute(workbook(*rows),"1.xlsx",true)
        assertTrue(next.columns.unknown.isEmpty())
        assertEquals(listOf("jejum" to now,"ignore" to now),next.columns.taught.map { it.target to it.taughtAt })
        assertTrue(next.issues.none { it.message.contains("usou a posição") || it.message.contains("de fora da carga") })
        assertTrue(next.columns.pending.none { it.key == "jejum" })
        ForgetBirthColumnAliasUseCase(aliases,access,audit).execute("OBSERVACOES DA EQUIPE")
        assertEquals(listOf("OBSERVACOES DA EQUIPE"),importer.execute(workbook(*rows),"1.xlsx",true).columns.unknown.map { it.key })
    }

    @Test fun `apagar mes exige administrador e confirmacao e guarda copia`() {
        val deletions = InMemoryBirthMonthDeletions(store)
        listOf(BirthChecklist("P1","2026-10","planilha"),BirthChecklist("S1","2026-10","sistema"),BirthChecklist("P2","2026-09","planilha")).forEach { store[it.id] = it }
        val delete = DeleteBirthMonthUseCase(repository,deletions,access,audit,clock)
        val check = CheckBirthMonthDeletionQuery(repository,access)
        assertFailsWith<AccessDeniedException> { check.execute("2026-10") }
        user = AuthenticatedUser(UUID.randomUUID(),"admin@exemplo.test","Admin Fictício",Role.ADMIN,setOf("BIRTH_MONTH_DELETE"))
        assertEquals(listOf(2,1,1,2),check.execute("2026-10").let { listOf(it.total,it.fromSheet,it.fromScreen,it.blank) })
        assertEquals("outubro de 2026",BirthImportMapper.monthCheck(check.execute("2026-10")).confirm)
        assertFailsWith<ValidationException> { delete.execute("2026-10","2026-09") }
        assertFailsWith<ValidationException> { delete.execute("2026-10","novembro de 2026") }
        assertEquals(3,store.size)
        assertEquals(2,delete.execute("2026-10","  Outubro  de 2026 ").deleted)
        assertEquals(setOf("P2"),store.keys)
        assertEquals(listOf("P1","S1"),deletions.copies.single().second.map { it.id })
        assertTrue(audits.last().details.startsWith("Apagou o mês 2026-10: 2 checklists (1 da planilha, 1 da tela)"))
    }
}
