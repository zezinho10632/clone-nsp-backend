package com.nsp.dashboard.surgery.adapter.rest

import com.nsp.dashboard.shared.spreadsheet.IGNORE_COLUMN
import com.nsp.dashboard.shared.spreadsheet.ImportColumnsReading
import com.nsp.dashboard.shared.spreadsheet.MonthConfirmation
import com.nsp.dashboard.shared.web.ImportChangesMapper
import com.nsp.dashboard.surgery.adapter.rest.response.*
import com.nsp.dashboard.surgery.domain.*
import com.nsp.dashboard.surgery.usecase.command.SurgeryChecklistDeleted
import com.nsp.dashboard.surgery.usecase.command.SurgeryImportResult
import com.nsp.dashboard.surgery.usecase.command.SurgeryMonthDeleted

object SurgeryImportMapper {
    private fun label(target: String) = if (target == IGNORE_COLUMN) null else SurgeryFormsQuestions.label(target)
    fun result(r: SurgeryImportResult) = SurgeryImportResponse(r.months.map { SurgeryImportMonthResponse(it.competence,it.created,it.updated,it.unchanged,it.skipped) },
        r.issues.map { SurgeryImportIssueResponse(it.row,it.message) }, r.sectors.map { SurgeryImportSectorResponse(it.sector,it.label,it.rows) },
        columns(r.columns), r.batchId, ImportChangesMapper.changes(r.changes))
    fun columns(c: ImportColumnsReading) = SurgeryImportColumnsResponse(c.canTeach,
        c.unknown.map { SurgeryUnknownColumnResponse(it.letter,it.title,it.key,it.examples,it.otherValues,it.filled) },
        c.taught.map { SurgeryTaughtColumnResponse(it.letter,it.title,it.key,it.target,label(it.target),it.target == IGNORE_COLUMN,it.explicit,it.taughtAt,it.taughtByName) },
        c.pending.map { SurgeryPendingQuestionResponse(it.key,it.label,it.number,it.column,it.expected) })
    fun batch(b: SurgeryImportBatch) = SurgeryImportBatchResponse(b.id,b.fileName,b.sector,b.sector?.let(SurgeryCatalog.sectors::get),
        b.months.map { SurgeryImportBatchMonthResponse(it.competence,it.created,it.updated,it.unchanged,it.skipped) },
        b.created,b.updated,b.unchanged,b.skipped,b.loadedById,b.loadedByName,b.loadedAt,b.undone,b.undoneAt,b.undoneById,b.undoneByName)
    fun undo(p: SurgeryUndoPlan) = SurgeryImportUndoResponse(batch(p.batch),p.executed,p.deleted,p.restored,p.kept,p.keptChangedLater,p.keptClosedMonth,p.gone,
        p.months.map { SurgeryImportUndoMonthResponse(it.competence,it.deleted,it.restored,it.kept,it.gone) },
        ImportChangesMapper.changes(p.restoredChanges),ImportChangesMapper.refs(p.deletedItems))
    fun alias(a: SurgeryColumnAlias) = SurgeryColumnAliasResponse(a.key,a.title,a.target,label(a.target),a.target == IGNORE_COLUMN,a.taughtById,a.taughtByName,a.taughtAt)
    fun monthCheck(c: SurgeryMonthCount) = SurgeryMonthDeleteCheckResponse(c.competence,c.sector,c.sector?.let(SurgeryCatalog.sectors::get),c.total,c.fromSheet,
        c.fromScreen,c.complete,c.inProgress,c.hh,c.cc,MonthConfirmation.text(c.competence))
    fun monthDeleted(d: SurgeryMonthDeleted) = SurgeryMonthDeleteResponse(d.count.competence,d.count.sector,d.count.sector?.let(SurgeryCatalog.sectors::get),
        d.deleted,d.count.fromSheet,d.count.fromScreen,d.backupId)
    fun checklistDeleted(d: SurgeryChecklistDeleted) = SurgeryChecklistDeleteResponse(d.id,d.competence,d.sector,d.sector?.let(SurgeryCatalog.sectors::get),d.backupId)
}
