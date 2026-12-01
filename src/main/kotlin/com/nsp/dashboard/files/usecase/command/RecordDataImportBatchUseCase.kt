package com.nsp.dashboard.files.usecase.command

import com.nsp.dashboard.files.domain.*
import com.nsp.dashboard.files.usecase.port.DataImportBatchPort
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.temporal.ChronoUnit
import java.util.UUID

data class RecordedImport<T>(val result: T, val batchId: UUID?)

/**
 * Envolve uma carga (já na transação dela): tira a foto das linhas dos períodos, deixa a carga gravar, tira a foto de novo e guarda o lote
 * com a diferença. Carga que não mudou nada não gera lote. Falha em qualquer ponto desfaz tudo junto com a carga.
 */
@Component
class RecordDataImportBatchUseCase(private val batches: DataImportBatchPort, private val user: CurrentUserProvider, private val clock: Clock) {
    @Transactional
    fun <T> around(kind: DataImportKind, fileName: String, year: Int, periodIds: Collection<UUID>, load: () -> T): RecordedImport<T> {
        val author = user.require()
        val before = batches.snapshot(periodIds)
        val result = load()
        val items = DataImportDiff.between(before, batches.snapshot(periodIds))
        if (items.isEmpty()) return RecordedImport(result, null)
        val monthOf = batches.periodMonths(items.map { it.periodId })
        val months = items.groupBy { monthOf[it.periodId] ?: 0 }.toSortedMap().map { (month, rows) ->
            DataImportBatchMonth(month, rows.count { it.action == DataImportAction.CREATED }, rows.count { it.action == DataImportAction.UPDATED }, rows.count { it.action == DataImportAction.DELETED }) }
        val batch = batches.save(DataImportBatch(UUID.randomUUID(), kind, fileName, year, months, months.sumOf { it.created }, months.sumOf { it.updated },
            months.sumOf { it.deleted }, author.id, author.name, clock.instant().truncatedTo(ChronoUnit.MICROS)), items)
        return RecordedImport(result, batch.id)
    }
}
