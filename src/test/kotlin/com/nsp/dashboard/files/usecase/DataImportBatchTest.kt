package com.nsp.dashboard.files.usecase

import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.files.domain.*
import com.nsp.dashboard.files.usecase.command.UndoDataImportBatchUseCase
import com.nsp.dashboard.files.usecase.query.ListDataImportBatchesQuery
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.authorization.AuthenticatedUser
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.shared.domain.ConflictException
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.UUID
import kotlin.test.*

/** Lote e desfazer da planilha mensal e da lista do ano, com linhas fictícias em memória. */
class DataImportBatchTest {
    private val admin = AuthenticatedUser(UUID.randomUUID(), "admin@exemplo.test", "Admin Fictício", Role.ADMIN, setOf("SPREADSHEET_IMPORT"))
    private val current = mockk<CurrentUserProvider> { every { require() } returns admin }
    private val audit = mockk<RegisterAuditEntryUseCase>(relaxed = true)
    private val store = InMemoryDataImportBatches()
    private val recorder = recorderFor(store, current)
    private val undo = UndoDataImportBatchUseCase(store, current, audit, fixedClock)
    private val period = UUID.randomUUID(); private val other = UUID.randomUUID()
    private val before = Instant.parse("2026-11-01T10:00:00Z"); private val loaded = Instant.parse("2026-12-01T12:00:00Z")
    private val manual = UUID.randomUUID(); private val updatedRow = UUID.randomUUID(); private val keptRow = UUID.randomUUID()

    init { store.periods[period] = "OPEN" to 11; store.periods[other] = "OPEN" to 10 }

    /** Carga fictícia: cria uma linha, altera outra, apaga uma lançada à mão e não toca na quarta. */
    private fun load(): RecordedLoad {
        store.put("notifications_by_classification", updatedRow, period, mapOf("quantity" to 3), before)
        store.put("notifications_by_classification", manual, period, mapOf("quantity" to 7, "natural_key" to "queda"), before)
        store.put("notifications_by_classification", keptRow, period, mapOf("quantity" to 1), before)
        val created = UUID.randomUUID()
        val recorded = recorder.around(DataImportKind.NOTIFICATION_LIST, "lista.xlsx", 2026, listOf(period)) {
            store.put("notifications_by_classification", created, period, mapOf("quantity" to 5), loaded)
            store.touch("notifications_by_classification", updatedRow, loaded, mapOf("quantity" to 9))
            store.remove("notifications_by_classification", manual)
        }
        return RecordedLoad(recorded.batchId!!, created)
    }
    private data class RecordedLoad(val batchId: UUID, val created: UUID)
    private fun quantity(id: UUID) = store.rows["notifications_by_classification" to id]?.content?.get("quantity")

    @Test fun `a carga guarda o que criou, alterou e apagou, com a linha anterior`() {
        val (batchId, created) = load()
        val batch = store.get(batchId, false)!!
        assertEquals(listOf(1, 1, 1), listOf(batch.created, batch.updated, batch.deleted))
        assertEquals(listOf(DataImportBatchMonth(11, 1, 1, 1)), batch.months)
        val items = store.items(batchId).associateBy { it.rowId }
        assertEquals(DataImportAction.CREATED, items.getValue(created).action); assertNull(items.getValue(created).previous)
        assertEquals(DataImportAction.UPDATED, items.getValue(updatedRow).action); assertTrue(items.getValue(updatedRow).previous!!.contains("\"quantity\":3"))
        assertEquals(DataImportAction.DELETED, items.getValue(manual).action); assertNull(items.getValue(manual).savedUpdatedAt)
        assertFalse(items.containsKey(keptRow))
        assertEquals(listOf(batchId), ListDataImportBatchesQuery(store).execute().map { it.id })
    }

    @Test fun `carga que nao mudou nada nao gera lote`() {
        store.put("adverse_events", UUID.randomUUID(), period, mapOf("quantity_cases" to 1), before)
        assertNull(recorder.around(DataImportKind.MONTHLY, "mes.xlsx", 2026, listOf(period)) { }.batchId)
        assertTrue(store.list(10).isEmpty())
    }

    @Test fun `desfazer apaga a criada, volta a alterada e devolve a apagada`() {
        val (batchId, created) = load()
        val check = undo.execute(batchId, dry = true)
        assertEquals(listOf(1, 1, 1, 0, 0), listOf(check.deleted, check.restored, check.reinserted, check.kept, check.gone)); assertFalse(check.executed)
        assertEquals(9, quantity(updatedRow)); assertNotNull(quantity(created)) // o ensaio não mexeu em nada
        val result = undo.execute(batchId, dry = false)
        assertTrue(result.executed); assertNotNull(result.batch.undoneAt)
        assertNull(quantity(created)); assertEquals(3, quantity(updatedRow)); assertEquals(7, quantity(manual)); assertEquals(1, quantity(keptRow))
        assertEquals(before, store.rows["notifications_by_classification" to updatedRow]!!.updatedAt)
        // Auditoria só com contagens, arquivo e id do lote.
        verify(exactly = 1) { audit.execute(match { it.resource == "DataImportUndo" && it.details.contains("lista.xlsx") && it.details.contains("1 apagados") && !it.details.contains("queda") }) }
        val again = assertFailsWith<ConflictException> { undo.execute(batchId, dry = false) }
        assertEquals("IMPORT_ALREADY_UNDONE", again.code)
    }

    @Test fun `o que mudou depois da carga fica como esta`() {
        val (batchId, created) = load()
        store.touch("notifications_by_classification", created, loaded.plusSeconds(60), mapOf("quantity" to 6))   // corrigido na tela depois
        store.touch("notifications_by_classification", updatedRow, loaded.plusSeconds(90), mapOf("quantity" to 11))
        val result = undo.execute(batchId, dry = false)
        assertEquals(listOf(0, 0, 1, 2), listOf(result.deleted, result.restored, result.reinserted, result.keptChangedLater))
        assertEquals(6, quantity(created)); assertEquals(11, quantity(updatedRow)); assertEquals(7, quantity(manual))
    }

    @Test fun `lancamento novo no lugar da linha apagada nao e pisado`() {
        val (batchId, _) = load()
        store.put("notifications_by_classification", UUID.randomUUID(), period, mapOf("quantity" to 2, "natural_key" to "queda"), loaded.plusSeconds(30))
        val result = undo.execute(batchId, dry = false)
        assertEquals(0, result.reinserted); assertEquals(1, result.keptChangedLater); assertNull(quantity(manual))
        assertEquals(3, quantity(updatedRow))
    }

    @Test fun `periodo fechado e linha que ja nao existe ficam como estao`() {
        val (batchId, created) = load()
        store.periods[period] = "CLOSED" to 11
        val closed = undo.execute(batchId, dry = true)
        assertEquals(listOf(0, 0, 0, 3), listOf(closed.deleted, closed.restored, closed.reinserted, closed.keptClosedMonth))
        store.periods[period] = "OPEN" to 11
        store.remove("notifications_by_classification", created)
        assertEquals(1, undo.execute(batchId, dry = false).gone)
    }

    @Test fun `politica do desfazer`() {
        val row = UUID.randomUUID()
        val updated = DataImportItem("t", row, period, DataImportAction.UPDATED, "{}", loaded)
        assertEquals(DataUndoOutcome.RESTORE, DataUndoPolicy.outcome(updated, CurrentDataRow(loaded), "OPEN"))
        assertEquals(DataUndoOutcome.KEPT_CHANGED, DataUndoPolicy.outcome(updated, CurrentDataRow(loaded.plusMillis(1)), "OPEN"))
        assertEquals(DataUndoOutcome.GONE, DataUndoPolicy.outcome(updated, null, "OPEN"))
        val deleted = DataImportItem("t", row, period, DataImportAction.DELETED, "{}", null)
        assertEquals(DataUndoOutcome.GONE, DataUndoPolicy.outcome(deleted, null, null))
        assertEquals(DataUndoOutcome.REINSERT, DataUndoPolicy.outcome(deleted, null, "OPEN"))
    }
}
