package com.nsp.dashboard.files.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.files.domain.*
import com.nsp.dashboard.files.usecase.port.DataImportBatchPort
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.shared.domain.ConflictException
import com.nsp.dashboard.shared.domain.NotFoundException
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.temporal.ChronoUnit
import java.util.UUID

/**
 * Desfazer uma carga da planilha mensal ou da lista do ano. `dry` = ensaio: só conta. O que a carga criou é apagado; o que alterou volta à linha
 * anterior; o que apagou (a lista do ano troca as classificações do mês) volta. O que mudou depois da carga, o que está em mês fechado e o que
 * já foi lançado de novo no lugar ficam como estão; o que já não existe só é contado. Lote já desfeito: 409. Uma transação só.
 */
@Component
class UndoDataImportBatchUseCase(private val batches: DataImportBatchPort, private val user: CurrentUserProvider,
    private val audit: RegisterAuditEntryUseCase, private val clock: Clock) {
    @Transactional
    fun execute(batchId: UUID, dry: Boolean): DataUndoPlan {
        val author = user.require()
        val batch = batches.get(batchId, lock = !dry) ?: throw NotFoundException("DataImportBatch", batchId, message = "Carga não encontrada")
        if (batch.undone) throw ConflictException("Esta carga já foi desfeita por ${batch.undoneByName} em ${SHOWN.format(batch.undoneAt)}", "IMPORT_ALREADY_UNDONE")
        val months = batches.periodMonths(batches.items(batchId).map { it.periodId })
        val plan = batches.items(batchId).map { item ->
            item to DataUndoPolicy.outcome(item, batches.current(item.table, item.rowId), batches.periodStatus(item.periodId))
        }
        if (!dry) {
            // Criadas primeiro (libera a chave), depois as alteradas e por fim as apagadas pela carga.
            plan.filter { it.second == DataUndoOutcome.DELETE }.forEach { batches.remove(it.first.table, it.first.rowId) }
            plan.filter { it.second == DataUndoOutcome.RESTORE }.forEach { batches.restore(batchId, it.first.table, it.first.rowId) }
        }
        val reinserted = plan.filter { it.second == DataUndoOutcome.REINSERT }.map { (item, _) ->
            if (dry) true else batches.reinsert(batchId, item.table, item.rowId)
        }
        // Reinserção que bateu em outra linha de mesma chave vira "mudou depois".
        fun outcomes() = plan.map { it.second }
        val blocked = reinserted.count { !it }
        fun count(o: DataUndoOutcome) = outcomes().count { it == o }
        val perMonth = plan.groupBy { months[it.first.periodId] ?: 0 }.toSortedMap().map { (month, rows) ->
            DataUndoMonth(month, rows.count { it.second == DataUndoOutcome.DELETE }, rows.count { it.second == DataUndoOutcome.RESTORE }, rows.count { it.second == DataUndoOutcome.REINSERT },
                rows.count { it.second == DataUndoOutcome.KEPT_CHANGED || it.second == DataUndoOutcome.KEPT_CLOSED }, rows.count { it.second == DataUndoOutcome.GONE })
        }
        val result = DataUndoPlan(batch, count(DataUndoOutcome.DELETE), count(DataUndoOutcome.RESTORE), count(DataUndoOutcome.REINSERT) - blocked,
            count(DataUndoOutcome.KEPT_CHANGED) + blocked, count(DataUndoOutcome.KEPT_CLOSED), count(DataUndoOutcome.GONE), perMonth, executed = !dry)
        if (dry) return result
        val now = clock.instant().truncatedTo(ChronoUnit.MICROS)
        batches.markUndone(batchId, author.id, author.name, now)
        // Só contagens, arquivo e id do lote: nenhum valor de célula nem nome de unidade.
        audit.execute(RegisterAuditEntryInput(AuditAction.UPSERT_BATCH, "DataImportUndo",
            "Desfez a carga ${batch.id} (${batch.fileName}): ${result.deleted} apagados, ${result.restored} voltaram ao que eram, ${result.reinserted} foram devolvidos, " +
                "${result.kept} ficaram como estavam (${result.keptChangedLater} mudaram depois, ${result.keptClosedMonth} em mês fechado), ${result.gone} já não existiam", null, batch.year))
        return result.copy(batch = batch.copy(undoneAt = now, undoneById = author.id, undoneByName = author.name))
    }
    private companion object {
        val SHOWN: java.time.format.DateTimeFormatter = java.time.format.DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm").withZone(java.time.ZoneId.of("America/Sao_Paulo"))
    }
}
