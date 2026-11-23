package com.nsp.dashboard.birth.adapter.rest

import com.nsp.dashboard.birth.adapter.rest.response.*
import com.nsp.dashboard.birth.domain.*
import com.nsp.dashboard.birth.usecase.command.BirthImportResult
import com.nsp.dashboard.birth.usecase.command.BirthMonthDeleted
import com.nsp.dashboard.shared.spreadsheet.IGNORE_COLUMN
import com.nsp.dashboard.shared.spreadsheet.ImportColumnsReading
import com.nsp.dashboard.shared.spreadsheet.MonthConfirmation
import com.nsp.dashboard.shared.web.ImportChangesMapper

object BirthImportMapper {
    private fun label(target: String) = if (target == IGNORE_COLUMN) null else BirthImportTargets.label(target)
    fun result(r: BirthImportResult) = BirthImportResponse(r.months.map { BirthImportMonthResponse(it.competence,it.created,it.updated,it.unchanged,it.skipped) },
        r.issues.map { BirthImportIssueResponse(it.row,it.message) }, columns(r.columns), r.batchId, ImportChangesMapper.changes(r.changes))
    fun columns(c: ImportColumnsReading) = BirthImportColumnsResponse(c.canTeach,
        c.unknown.map { BirthUnknownColumnResponse(it.letter,it.title,it.key,it.examples,it.otherValues,it.filled) },
        c.taught.map { BirthTaughtColumnResponse(it.letter,it.title,it.key,it.target,label(it.target),it.target == IGNORE_COLUMN,it.explicit,it.taughtAt,it.taughtByName) },
        c.pending.map { BirthPendingQuestionResponse(it.key,it.label,it.number,it.column,it.expected) })
    fun batch(b: BirthImportBatch) = BirthImportBatchResponse(b.id,b.fileName,
        b.months.map { BirthImportBatchMonthResponse(it.competence,it.created,it.updated,it.unchanged,it.skipped) },
        b.created,b.updated,b.unchanged,b.skipped,b.loadedById,b.loadedByName,b.loadedAt,b.undone,b.undoneAt,b.undoneById,b.undoneByName)
    fun undo(p: BirthUndoPlan) = BirthImportUndoResponse(batch(p.batch),p.executed,p.deleted,p.restored,p.kept,p.keptChangedLater,p.gone,
        p.months.map { BirthImportUndoMonthResponse(it.competence,it.deleted,it.restored,it.kept,it.gone) },
        ImportChangesMapper.changes(p.restoredChanges),ImportChangesMapper.refs(p.deletedItems))
    fun alias(a: BirthColumnAlias) = BirthColumnAliasResponse(a.key,a.title,a.target,label(a.target),a.target == IGNORE_COLUMN,a.taughtById,a.taughtByName,a.taughtAt)
    fun monthCheck(c: BirthMonthCount) = BirthMonthDeleteCheckResponse(c.competence,c.total,c.fromSheet,c.fromScreen,c.complete,c.partial,c.blank,MonthConfirmation.text(c.competence))
    fun monthDeleted(d: BirthMonthDeleted) = BirthMonthDeleteResponse(d.count.competence,d.deleted,d.count.fromSheet,d.count.fromScreen,d.backupId)
}
