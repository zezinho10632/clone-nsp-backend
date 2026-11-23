package com.nsp.dashboard.surgery.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.shared.domain.ConflictException
import com.nsp.dashboard.shared.domain.NotFoundException
import com.nsp.dashboard.surgery.domain.*
import com.nsp.dashboard.surgery.usecase.authorization.SurgeryAccessPolicy
import com.nsp.dashboard.surgery.usecase.port.*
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
 * anterior guardado; o que mudou depois do lote (corrigido na tela ou mexido por outra carga) e o que está em mês fechado ficam como estão;
 * o que já não existe (mês apagado) só é contado. Lote já desfeito → 409.
 */
@Component
class UndoSurgeryImportBatchUseCase(private val batches: SurgeryImportBatchPort, private val repository: SurgeryRepositoryPort,
    private val periods: SurgeryImportPeriodPort, private val access: SurgeryAccessPolicy,
    private val audit: RegisterAuditEntryUseCase, private val clock: Clock) {
    @Transactional
    fun execute(batchId: UUID, dry: Boolean): SurgeryUndoPlan {
        val user = access.requireImport()
        val batch = batches.get(batchId,lock = !dry) ?: throw NotFoundException("SurgeryImportBatch",batchId,message = "Carga não encontrada")
        if (batch.undone) throw ConflictException("Esta carga já foi desfeita por ${batch.undoneByName} em ${SHOWN.format(batch.undoneAt)}","IMPORT_ALREADY_UNDONE")
        val plan = batches.items(batchId).map { item ->
            val current = repository.get(item.checklistId)
            val closed = current != null && ((current.sector != null && periods.closed(current.sector,current.competence,!dry)) ||
                (item.action == SurgeryImportBatchAction.UPDATED && item.previousSector != null && item.previousCompetence != null &&
                    periods.closed(item.previousSector,item.previousCompetence,!dry)))
            Triple(item,current,SurgeryUndoPolicy.outcome(item,current,closed))
        }
        // Antes e depois para a tela (calculado antes de mexer em qualquer coisa). Nunca entra na auditoria.
        val restoredChanges = ImportChangeCollector<ImportChangedChecklist>()
        val deletedItems = ImportChangeCollector<ImportChecklistRef>()
        plan.forEach { (item,current,outcome) ->
            if (outcome == SurgeryUndoOutcome.DELETE) SurgeryChecklistDiff.ref(current!!).let { ref -> deletedItems.add(ref) { ref } }
            if (outcome == SurgeryUndoOutcome.RESTORE) restoredChanges.add(SurgeryChecklistDiff.ref(current!!)) {
                batches.previous(batchId,item.checklistId)?.let { SurgeryChecklistDiff.changed(current!!,it,current.row) } ?: ImportChangedChecklist(SurgeryChecklistDiff.ref(current!!),emptyList()) }
        }
        if (!dry) plan.forEach { (item,_,outcome) ->
            when (outcome) {
                SurgeryUndoOutcome.DELETE -> batches.remove(item.checklistId)
                SurgeryUndoOutcome.RESTORE -> batches.restore(batchId,item.checklistId)
                else -> {}
            }
        }
        fun count(o: SurgeryUndoOutcome) = plan.count { it.third == o }
        val months = plan.groupBy { it.second?.competence ?: it.first.competence }.toSortedMap().map { (c,rows) ->
            SurgeryUndoMonth(c,rows.count { it.third == SurgeryUndoOutcome.DELETE },rows.count { it.third == SurgeryUndoOutcome.RESTORE },
                rows.count { it.third == SurgeryUndoOutcome.KEPT_CHANGED || it.third == SurgeryUndoOutcome.KEPT_CLOSED },rows.count { it.third == SurgeryUndoOutcome.GONE })
        }
        val result = SurgeryUndoPlan(batch,count(SurgeryUndoOutcome.DELETE),count(SurgeryUndoOutcome.RESTORE),count(SurgeryUndoOutcome.KEPT_CHANGED),
            count(SurgeryUndoOutcome.KEPT_CLOSED),count(SurgeryUndoOutcome.GONE),months,executed = !dry,
            restoredChanges = restoredChanges.list(),deletedItems = deletedItems.list())
        if (dry) return result
        val now = clock.instant().truncatedTo(ChronoUnit.MICROS)
        batches.markUndone(batchId,user.id,user.name,now)
        // Só contagens, arquivo e id do lote: nada de registro, iniciais ou valor de célula (LGPD).
        audit.execute(RegisterAuditEntryInput(AuditAction.SURGERY_UPDATE,"Cirurgia Segura",
            "Desfez a carga ${batch.id} (${batch.fileName}): ${result.deleted} apagados, ${result.restored} voltaram ao que eram, " +
                "${result.kept} ficaram como estavam (${result.keptChangedLater} mudaram depois, ${result.keptClosedMonth} em mês fechado), ${result.gone} já não existiam"))
        return result.copy(batch = batch.copy(undoneAt = now,undoneById = user.id,undoneByName = user.name))
    }
    private companion object {
        val SHOWN: java.time.format.DateTimeFormatter = java.time.format.DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm").withZone(java.time.ZoneId.of("America/Sao_Paulo"))
    }
}
