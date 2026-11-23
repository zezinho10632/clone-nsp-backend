package com.nsp.dashboard.birth.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.shared.domain.ConflictException
import com.nsp.dashboard.shared.domain.NotFoundException
import com.nsp.dashboard.birth.domain.*
import com.nsp.dashboard.birth.usecase.authorization.BirthAccessPolicy
import com.nsp.dashboard.birth.usecase.port.*
import com.nsp.dashboard.shared.spreadsheet.ImportChangeCollector
import com.nsp.dashboard.shared.spreadsheet.ImportChangedChecklist
import com.nsp.dashboard.shared.spreadsheet.ImportChecklistRef
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.temporal.ChronoUnit
import java.util.UUID

/**
 * Desfazer uma carga da planilha (V36). `dry` = ensaio: só conta. Os criados pelo lote são apagados; os atualizados voltam ao registro
 * anterior guardado; o que mudou depois do lote (corrigido na tela ou mexido por outra carga) fica como está (o Parto não tem mês fechado, decisão de 08/11);
 * o que já não existe (mês apagado) só é contado. Lote já desfeito → 409.
 */
@Component
class UndoBirthImportBatchUseCase(private val batches: BirthImportBatchPort, private val repository: BirthRepositoryPort,
    private val access: BirthAccessPolicy,
    private val audit: RegisterAuditEntryUseCase, private val clock: Clock) {
    @Transactional
    fun execute(batchId: UUID, dry: Boolean): BirthUndoPlan {
        val user = access.requireImport()
        val batch = batches.get(batchId,lock = !dry) ?: throw NotFoundException("BirthImportBatch",batchId,message = "Carga não encontrada")
        if (batch.undone) throw ConflictException("Esta carga já foi desfeita por ${batch.undoneByName} em ${SHOWN.format(batch.undoneAt)}","IMPORT_ALREADY_UNDONE")
        val plan = batches.items(batchId).map { item ->
            val current = repository.get(item.checklistId)
            Triple(item,current,BirthUndoPolicy.outcome(item,current))
        }
        // Antes e depois para a tela (calculado antes de mexer em qualquer coisa). Nunca entra na auditoria.
        val restoredChanges = ImportChangeCollector<ImportChangedChecklist>()
        val deletedItems = ImportChangeCollector<ImportChecklistRef>()
        plan.forEach { (item,current,outcome) ->
            if (outcome == BirthUndoOutcome.DELETE) BirthChecklistDiff.ref(current!!).let { ref -> deletedItems.add(ref) { ref } }
            if (outcome == BirthUndoOutcome.RESTORE) restoredChanges.add(BirthChecklistDiff.ref(current!!)) {
                batches.previous(batchId,item.checklistId)?.let { BirthChecklistDiff.changed(current!!,it,current.row) } ?: ImportChangedChecklist(BirthChecklistDiff.ref(current!!),emptyList()) }
        }
        if (!dry) plan.forEach { (item,_,outcome) ->
            when (outcome) {
                BirthUndoOutcome.DELETE -> batches.remove(item.checklistId)
                BirthUndoOutcome.RESTORE -> batches.restore(batchId,item.checklistId)
                else -> {}
            }
        }
        fun count(o: BirthUndoOutcome) = plan.count { it.third == o }
        val months = plan.groupBy { it.second?.competence ?: it.first.competence }.toSortedMap().map { (c,rows) ->
            BirthUndoMonth(c,rows.count { it.third == BirthUndoOutcome.DELETE },rows.count { it.third == BirthUndoOutcome.RESTORE },
                rows.count { it.third == BirthUndoOutcome.KEPT_CHANGED },rows.count { it.third == BirthUndoOutcome.GONE })
        }
        val result = BirthUndoPlan(batch,count(BirthUndoOutcome.DELETE),count(BirthUndoOutcome.RESTORE),count(BirthUndoOutcome.KEPT_CHANGED),
            count(BirthUndoOutcome.GONE),months,executed = !dry,
            restoredChanges = restoredChanges.list(),deletedItems = deletedItems.list())
        if (dry) return result
        val now = clock.instant().truncatedTo(ChronoUnit.MICROS)
        batches.markUndone(batchId,user.id,user.name,now)
        // Só contagens, arquivo e id do lote: nada de registro, iniciais ou valor de célula (LGPD).
        audit.execute(RegisterAuditEntryInput(AuditAction.BIRTH_UPDATE,"Parto Seguro",
            "Desfez a carga ${batch.id} (${batch.fileName}): ${result.deleted} apagados, ${result.restored} voltaram ao que eram, " +
                "${result.kept} ficaram como estavam (mudaram depois), ${result.gone} já não existiam"))
        return result.copy(batch = batch.copy(undoneAt = now,undoneById = user.id,undoneByName = user.name))
    }
    private companion object {
        val SHOWN: java.time.format.DateTimeFormatter = java.time.format.DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm").withZone(java.time.ZoneId.of("America/Sao_Paulo"))
    }
}
