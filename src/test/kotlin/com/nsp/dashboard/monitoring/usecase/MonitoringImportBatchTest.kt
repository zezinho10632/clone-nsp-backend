package com.nsp.dashboard.monitoring.usecase

import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.query.GetUserReferenceQuery
import com.nsp.dashboard.identity.usecase.query.UserReference
import com.nsp.dashboard.monitoring.MonitoringFixtures as F
import com.nsp.dashboard.monitoring.domain.*
import com.nsp.dashboard.monitoring.domain.legacySectorRules
import com.nsp.dashboard.monitoring.usecase.authorization.MonitoringAccessPolicy
import com.nsp.dashboard.monitoring.usecase.command.*
import com.nsp.dashboard.monitoring.usecase.port.*
import com.nsp.dashboard.monitoring.usecase.query.ListMonitoringColumnAliasesQuery
import com.nsp.dashboard.monitoring.usecase.query.ListMonitoringImportBatchesQuery
import com.nsp.dashboard.monitoring.usecase.query.PreviewMonitoringImportQuery
import com.nsp.dashboard.organization.domain.PeriodStatus
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import com.nsp.dashboard.organization.usecase.port.PeriodReference
import com.nsp.dashboard.organization.usecase.port.SectorReference
import com.nsp.dashboard.shared.domain.AccessDeniedException
import com.nsp.dashboard.shared.domain.ConflictException
import com.nsp.dashboard.shared.domain.ValidationException
import com.nsp.dashboard.shared.spreadsheet.IGNORE_COLUMN
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.*

/**
 * Cargas feitas, desfazer (os 4 casos), ensinar coluna e a recarga com outro "quem lançou" (V39). Dados fictícios, sem banco:
 * o repositório e as portas de lote e de apelidos são em memória; o SQL está em `MonitoringImportBatchesMigrationTest`.
 */
class MonitoringImportBatchTest {
    private val fields = F.fieldsWithNeonatal()
    private val sector = SectorReference(UUID.randomUUID(), "UTI FICTICIA", true)
    private var periodStatus = PeriodStatus.OPEN
    private val period get() = PeriodReference(periodId, sector, 10, 2026, periodStatus, true)
    private val periodId = UUID.randomUUID()
    private val ana = UserReference(UUID.randomUUID(), "Ana Colaboradora", "ana@exemplo.test", Role.COLLABORATOR, true)
    private val gestora = UserReference(UUID.randomUUID(), "Gestora Fictícia", "gestora@exemplo.test", Role.MANAGER, true)
    private val admin = UserReference(UUID.randomUUID(), "Admin Fictício", "admin@exemplo.test", Role.ADMIN, true)
    private var who = admin
    private var now = Instant.parse("2026-11-10T12:00:00Z")
    private val clock = object : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId?) = this
        override fun instant() = now
    }

    // --- repositório e portas em memória ---
    private val store = linkedMapOf<UUID, MonitoringEntry>()
    private val fixes = mutableListOf<MonitoringFix>()
    private var distribution: MonitoringDistribution? = MonitoringDistribution(periodId, "2026-10", sector.id, MonitoringUser(ana.id, ana.name, ana.email))
    private val repository = mockk<MonitoringRepositoryPort>(relaxed = true) {
        every { fields() } returns fields
        every { sectorRules() } returns legacySectorRules(sector.id to sector.name)
        every { entry(any()) } answers { store[firstArg()] }
        every { entries(any()) } answers { store.values.toList() }
        every { saveEntry(any()) } answers { store[firstArg<MonitoringEntry>().id] = firstArg() }
        every { distribution(any()) } answers { distribution }
        every { saveDistribution(any()) } answers { distribution = firstArg() }
        every { appendFix(any(), any()) } answers { fixes += firstArg<MonitoringFix>() }
    }
    private val batchRows = linkedMapOf<UUID, MonitoringImportBatch>()
    private val items = linkedMapOf<UUID, MutableList<MonitoringImportBatchItem>>()
    private val previousOf = mutableMapOf<Pair<UUID, UUID>, MonitoringEntry>()
    private val batches = object : MonitoringImportBatchPort {
        override fun create(batch: MonitoringImportBatch) { batchRows[batch.id] = batch; items[batch.id] = mutableListOf() }
        override fun record(batchId: UUID, item: MonitoringImportBatchItem) {
            if (items.getValue(batchId).none { it.entryId == item.entryId }) {
                items.getValue(batchId) += item
                if (item.action == MonitoringImportBatchAction.UPDATED) previousOf[batchId to item.entryId] = store.getValue(item.entryId)
            }
        }
        override fun finish(batchId: UUID, months: List<MonitoringImportBatchMonth>) { batchRows[batchId] = batchRows.getValue(batchId).copy(months = months) }
        override fun list(limit: Int) = batchRows.values.sortedByDescending { it.loadedAt }.take(limit)
        override fun get(id: UUID, lock: Boolean) = batchRows[id]
        override fun items(batchId: UUID) = items.getValue(batchId).toList()
        override fun previous(batchId: UUID, entryId: UUID) = previousOf[batchId to entryId]
        override fun restore(batchId: UUID, entryId: UUID) { store[entryId] = previousOf.getValue(batchId to entryId) }
        override fun remove(entryId: UUID) { store.remove(entryId) }
        override fun markUndone(batchId: UUID, byId: UUID, byName: String, at: Instant) { batchRows[batchId] = batchRows.getValue(batchId).copy(undoneAt = at, undoneById = byId, undoneByName = byName) }
    }
    private val aliasRows = linkedMapOf<String, MonitoringColumnAlias>()
    private val aliases = object : MonitoringColumnAliasPort {
        override fun list() = aliasRows.values.toList()
        override fun save(alias: MonitoringColumnAlias) { aliasRows[alias.key] = alias }
        override fun delete(key: String) = aliasRows.remove(key) != null
    }
    private val audits = mutableListOf<RegisterAuditEntryInput>()
    private val audit = mockk<RegisterAuditEntryUseCase> { every { execute(capture(audits)) } returns mockk() }
    private val organization = mockk<OrganizationLookupPort> {
        every { resolveSector(sector.id) } returns sector
        every { listPeriods(sector.id, 2026) } answers { listOf(period) }
        every { listSectors() } returns listOf(sector)
    }
    private val users = mockk<GetUserReferenceQuery> { every { execute(any()) } answers { listOf(ana, gestora, admin).first { it.id == firstArg() } } }
    private val access = mockk<MonitoringAccessPolicy>(relaxed = true) {
        every { user() } answers { MonitoringUser(who.id, who.name, who.email) }
        every { period(any(), sector.id, any()) } answers { period }
        every { require(any()) } answers { if (who.role == Role.COLLABORATOR) throw AccessDeniedException() }
    }
    private var sheets: List<ImportSheet> = emptyList()
    private val reader = mockk<MonitoringWorkbookReaderPort> { every { read(any()) } answers { sheets } }
    private val importer get() = ImportMonitoringWorkbookUseCase(access, reader, repository, mockk(relaxed = true), organization, users, mockk(relaxed = true), audit, clock, batches, aliases)
    private val undo get() = UndoMonitoringImportBatchUseCase(batches, repository, organization, access, audit, clock)

    private fun row(number: Int, vararg values: String) = ImportRow(number, values.map { ImportCell(it) })
    private val titles = arrayOf("UNIDADE", "REGISTRO", "NOME", "PULSEIRA", "PULSEIRA CORRETA", "DATA DO MONITORAMENTO", "RESPONSÁVEL PELO LANÇAMENTO")
    private fun line(record: String, name: String, pulseira: String, correct: String = "SIM", person: String = "Ana Colaboradora") =
        arrayOf("UTI FICTICIA", record, name, pulseira, correct, "20/10/2026", person)
    private fun meta01(vararg lines: Array<String>, titles: Array<String> = this.titles) = listOf(ImportSheet("META 01",
        listOf(row(1, *titles)) + lines.mapIndexed { i, cells -> row(i + 2, *cells) }.map { r -> ImportRow(r.number, r.cells.mapIndexed { c, cell -> if (c == 5 && cell != null && cell.text.isNotEmpty()) ImportCell(cell.text, LocalDate.of(2026, 10, 20)) else cell }) }))
    private fun input(author: UserReference = ana, dryRun: Boolean = false, columns: Map<String, String> = emptyMap()) =
        ImportMonitoringWorkbookInput(ByteArray(0), "tablet.xlsx", "2026-10", author.id, mapOf("UTI FICTICIA" to sector.id), null, dryRun, columns)
    private fun entryOf(record: String) = store.values.single { it.data.record == record }

    // ------------------------------------------------------------------ Cargas feitas

    @Test fun `ensaio nao cria carga e a gravacao cria carga com contagens e quem carregou`() {
        sheets = meta01(line("1001", "AB", "SIM"), line("1002", "CD", "NÃO"))
        importer.execute(input(dryRun = true))
        assertTrue(batchRows.isEmpty())
        who = admin
        val result = importer.execute(input())
        val batch = batchRows.getValue(result.batchId!!)
        assertEquals(listOf(2, 0, 0, 0), listOf(batch.created, batch.updated, batch.unchanged, batch.skipped))
        assertEquals(listOf("tablet.xlsx", admin.name), listOf(batch.fileName, batch.loadedByName))
        assertEquals(listOf("2026-10"), batch.months.map { it.competence })
        assertEquals(2, items.getValue(batch.id).count { it.action == MonitoringImportBatchAction.CREATED })
        assertEquals(listOf(batch.id), ListMonitoringImportBatchesQuery(batches, access).execute().map { it.id })
    }

    @Test fun `listar cargas exige a permissao de carregar`() {
        who = ana
        assertFailsWith<AccessDeniedException> { ListMonitoringImportBatchesQuery(batches, access).execute() }
        assertFailsWith<AccessDeniedException> { undo.execute(UUID.randomUUID(), dry = true) }
    }

    // ------------------------------------------------------------------ Desfazer: os 4 casos

    @Test fun `desfazer apaga o criado, devolve o atualizado e nao toca no que mudou depois da carga`() {
        sheets = meta01(line("1001", "AB", "SIM"), line("1002", "CD", "SIM"))
        importer.execute(input())
        val firstLoad = batchRows.keys.single()
        // Segunda carga (outra planilha): 1001 muda a pulseira, 1003 é novo.
        now = Instant.parse("2026-11-10T13:00:00Z")
        sheets = meta01(line("1001", "AB", "NÃO"), line("1003", "EF", "SIM"))
        val second = importer.execute(input()).batchId!!
        assertEquals(1, batchRows.getValue(second).updated); assertEquals(1, batchRows.getValue(second).created)
        val before = entryOf("1001").data.answers["01"]!!["pulseira"]
        assertEquals("NÃO", before)
        // Mudou depois na tela: o 1003 foi corrigido por alguém depois da carga.
        val edited = entryOf("1003")
        store[edited.id] = edited.copy(updatedAt = now.plusSeconds(600), data = edited.data.copy(bed = "Leito 7"))

        val check = undo.execute(second, dry = true)
        assertEquals(listOf(0, 1, 1, 0, 0), listOf(check.deleted, check.restored, check.keptChangedLater, check.keptClosedMonth, check.keptApproved))
        assertEquals("NÃO", entryOf("1001").data.answers["01"]!!["pulseira"], "o ensaio não grava nada")
        assertFalse(batchRows.getValue(second).undone)

        who = admin
        val done = undo.execute(second, dry = false)
        assertEquals("SIM", entryOf("1001").data.answers["01"]!!["pulseira"], "o atualizado voltou ao valor anterior")
        assertEquals("Leito 7", entryOf("1003").data.bed, "o que mudou depois fica")
        assertTrue(batchRows.getValue(second).undone)
        assertEquals(admin.name, done.batch.undoneByName)
        // O histórico guarda a volta como uma correção com o motivo.
        assertTrue(fixes.any { it.entryId == entryOf("1001").id && it.reason == "Carga tablet.xlsx desfeita" })

        // Desfazer a primeira carga apaga o que ela criou e ninguém mexeu (1001 e 1002); o 1003, corrigido na tela, fica.
        val undoFirst = undo.execute(firstLoad, dry = false)
        assertEquals(2, undoFirst.deleted)
        assertEquals(listOf("1003"), store.values.map { it.data.record })
    }

    @Test fun `mes fechado e unidade aprovada ficam como estao, com a contagem separada`() {
        sheets = meta01(line("1001", "AB", "SIM"))
        val load = importer.execute(input()).batchId!!
        periodStatus = PeriodStatus.CLOSED
        assertEquals(listOf(0, 1, 0), undo.execute(load, dry = true).let { listOf(it.deleted, it.keptClosedMonth, it.keptApproved) })
        periodStatus = PeriodStatus.OPEN
        distribution = distribution!!.copy(approved = MonitoringApproval(now, admin.id, admin.name))
        val plan = undo.execute(load, dry = false)
        assertEquals(listOf(0, 0, 1), listOf(plan.deleted, plan.keptClosedMonth, plan.keptApproved))
        assertEquals(1, plan.kept)
        assertEquals(1, store.size, "a unidade aprovada não perde o lançamento")
        assertTrue(batchRows.getValue(load).undone)
    }

    @Test fun `lancamento que ja nao existe so e contado e carga desfeita 409`() {
        sheets = meta01(line("1001", "AB", "SIM"))
        val load = importer.execute(input()).batchId!!
        store.clear()
        val plan = undo.execute(load, dry = false)
        assertEquals(listOf(0, 0, 1), listOf(plan.deleted, plan.restored, plan.gone))
        assertFailsWith<ConflictException> { undo.execute(load, dry = false) }
    }

    @Test fun `auditoria do desfazer e da carga so tem contagens, arquivo e id da carga`() {
        sheets = meta01(line("73917", "PACIENTE FICTICIO XYZ", "SIM"))
        val load = importer.execute(input()).batchId!!
        undo.execute(load, dry = false)
        assertEquals(2, audits.size)
        audits.forEach { assertTrue(it.details.contains(load.toString()), it.details); assertFalse(it.details.contains("XYZ") || it.details.contains("73917"), it.details) }
    }

    @Test fun `o antes e depois do desfazer mostra pergunta e valores sem revelar registro`() {
        sheets = meta01(line("1001", "A.B", "SIM"))
        importer.execute(input())
        now = now.plusSeconds(3600)
        sheets = meta01(line("1001", "A.B", "NÃO"))
        val second = importer.execute(input()).batchId!!
        val plan = undo.execute(second, dry = true)
        val item = plan.restoredChanges.items.single()
        assertEquals("AB", item.ref.initials)
        val field = item.fields.single { it.key == "answers.01.pulseira" }
        assertEquals(listOf("Não", "Sim"), listOf(field.before, field.after))
    }

    // ------------------------------------------------------------------ Quem lançou muda: sem duplicar

    @Test fun `mesma planilha carregada por outra pessoa atualiza os pacientes em vez de duplicar`() {
        sheets = meta01(line("1001", "AB", "SIM"), line("1002", "CD", "SIM"))
        who = admin; importer.execute(input(author = ana))
        assertEquals(2, store.size)
        val idsBefore = store.keys.toSet()
        now = now.plusSeconds(3600)
        who = admin; val again = importer.execute(input(author = admin))
        assertEquals(2, store.size, "não duplicou")
        assertEquals(idsBefore, store.keys.toSet(), "os ids já gravados não mudam")
        assertEquals(listOf(0, 2), listOf(again.created, again.unchanged))
        // E uma terceira pessoa também.
        who = gestora; importer.execute(input(author = gestora).copy(collaboratorId = ana.id))
        assertEquals(2, store.size)
    }

    @Test fun `lancamento gravado pelo id antigo, com o autor da carga, continua sendo atualizado`() {
        // Gravado como a versão anterior fazia: o id leva o id de quem carregou.
        val legacyId = MonitoringWorkbookImport.patientId("2026-10", sector.id, ana.id, "1001")
        val owner = MonitoringUser(ana.id, ana.name, ana.email)
        store[legacyId] = MonitoringEntry(legacyId, periodId, MonitoringEntryData("patient", "2026-10", sector.id, "AB", "1001",
            monitoringDate = LocalDate.of(2026, 10, 20), answers = mapOf("01" to mapOf("pulseira" to "SIM"))), owner, now, owner, now, fieldsVersion = fields.version)
        sheets = meta01(line("1001", "AB", "SIM", correct = "NÃO"))
        who = admin; importer.execute(input(author = admin))
        assertEquals(setOf(legacyId), store.keys, "o mesmo lançamento foi atualizado, nenhum novo")
        assertEquals("NÃO", store.getValue(legacyId).data.answers["01"]!!["pulseira_correta"])
    }

    @Test fun `duas pessoas que monitoraram o mesmo paciente continuam com dois lancamentos`() {
        sheets = meta01(line("1001", "AB", "SIM", person = "Ana Colaboradora"))
        importer.execute(input(author = ana))
        sheets = meta01(line("1001", "AB", "NÃO", person = "Bruna Outra"))
        importer.execute(input(author = ana))
        assertEquals(2, store.size)
    }

    @Test fun `planilha sem nome de quem preencheu usa o autor da carga como antes`() {
        sheets = meta01(line("1001", "AB", "SIM", person = ""))
        importer.execute(input(author = ana))
        assertEquals(setOf(MonitoringWorkbookImport.patientId("2026-10", sector.id, ana.id, "1001")), store.keys)
    }

    // ------------------------------------------------------------------ Ensinar coluna

    private val strange = arrayOf("UNIDADE", "REGISTRO", "NOME", "PULSEIRA", "PULSEIRA ZZ DO TABLET", "DATA DO MONITORAMENTO", "RESPONSÁVEL PELO LANÇAMENTO")
    private val key = "M01 PULSEIRA ZZ DO TABLET"
    private fun preview(columns: Map<String, String> = emptyMap()) = PreviewMonitoringImportQuery(access, reader, repository, mockk(relaxed = true) { every { aliases() } returns emptyMap() }, organization, aliases)
        .execute(ByteArray(0), "tablet.xlsx", columns)

    @Test fun `coluna desconhecida aparece com a letra, exemplos so de resposta conhecida e a lista de perguntas sem coluna`() {
        sheets = meta01(line("1001", "AB", "SIM", correct = "SIM"), titles = strange)
        val columns = preview().columns
        val unknown = columns.unknown.single()
        assertEquals(listOf("E", key), listOf(unknown.letter, unknown.key))
        assertEquals(listOf("SIM"), unknown.examples)
        assertTrue(columns.pending.any { it.key == "01:pulseira_correta" && it.expected })
        assertTrue(columns.taught.isEmpty())
    }

    @Test fun `escolher a pergunta liga a coluna, a carga grava a resposta e o apelido fica lembrado`() {
        sheets = meta01(line("1001", "AB", "SIM", correct = "NÃO"), titles = strange)
        val shown = preview(mapOf("M01 Pulseira ZZ do tablet" to "01:pulseira_correta")).columns
        assertTrue(shown.unknown.isEmpty())
        assertEquals(listOf("01:pulseira_correta", true), shown.taught.single().let { listOf(it.target, it.explicit) })
        // Ensaio não lembra.
        importer.execute(input(dryRun = true, columns = mapOf(key to "01:pulseira_correta")))
        assertTrue(aliasRows.isEmpty())
        // A carga grava a resposta e lembra.
        importer.execute(input(columns = mapOf(key to "01:pulseira_correta")))
        assertEquals("NÃO", entryOf("1001").data.answers["01"]!!["pulseira_correta"])
        assertEquals("01:pulseira_correta", aliasRows.getValue(key).target)
        // A próxima planilha com o mesmo título já vem ligada, sem escolher de novo, com quem ensinou e quando.
        who = admin
        val next = preview().columns
        assertTrue(next.unknown.isEmpty())
        assertEquals(listOf(false, "Admin Fictício"), next.taught.single().let { listOf(it.explicit, it.taughtByName) })
    }

    @Test fun `ignorar tira a coluna do aviso e esquecer a devolve`() {
        sheets = meta01(line("1001", "AB", "SIM"), titles = strange)
        importer.execute(input(columns = mapOf(key to IGNORE_COLUMN)))
        assertEquals(IGNORE_COLUMN, aliasRows.getValue(key).target)
        assertTrue(preview().columns.unknown.isEmpty())
        ForgetMonitoringColumnAliasUseCase(aliases, repository, access, audit).execute(key)
        assertEquals(1, preview().columns.unknown.size)
        assertEquals(emptyList(), ListMonitoringColumnAliasesQuery(aliases, repository, access).execute())
    }

    @Test fun `pergunta de outra meta, pergunta que nao existe e duas colunas para a mesma pergunta sao recusadas`() {
        sheets = meta01(line("1001", "AB", "SIM"), titles = strange)
        assertFailsWith<ValidationException> { preview(mapOf(key to "07:diaria")) }
        assertFailsWith<ValidationException> { preview(mapOf(key to "01:nao_existe")) }
        // Pergunta que a planilha já reconhece em outra coluna: recusa a escolha desta janela.
        assertFailsWith<ValidationException> { preview(mapOf(key to "01:pulseira")) }
    }

    @Test fun `a mesma coluna em outra aba e outra escolha`() {
        val tipos = arrayOf("UNIDADE", "REGISTRO", "NOME", "ESTRANHA DO TABLET", "DATA DO MONITORAMENTO", "RESPONSÁVEL PELO LANÇAMENTO")
        fun sheet(meta: String) = ImportSheet("META $meta", listOf(row(1, *tipos), ImportRow(2, listOf("UTI FICTICIA", "1001", "AB", "SIM", "20/10/2026", "Ana Colaboradora").mapIndexed { c, v -> if (c == 4) ImportCell(v, LocalDate.of(2026, 10, 20)) else ImportCell(v) })))
        sheets = listOf(sheet("06"), sheet("07"))
        val columns = preview(mapOf("M06 ESTRANHA DO TABLET" to "06:orientacao")).columns
        assertEquals(listOf("M07 ESTRANHA DO TABLET"), columns.unknown.map { it.key })
    }
}
