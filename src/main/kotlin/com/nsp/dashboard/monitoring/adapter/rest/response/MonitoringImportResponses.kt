package com.nsp.dashboard.monitoring.adapter.rest.response

import com.nsp.dashboard.shared.web.ImportChangesResponse
import com.nsp.dashboard.shared.web.ImportChecklistRefsResponse
import java.time.Instant
import java.util.UUID

data class MonitoringImportIssueResponse(val sheet: String?, val row: Int?, val unit: String?, val patient: String?, val message: String, val blocking: Boolean)
data class MonitoringImportUnitResponse(val source: String, val sectorId: UUID?, val sure: Boolean, val patients: Int, val hygiene: Int, val responsibleName: String?, val sent: Boolean)
data class MonitoringImportPreviewResponse(val fileName: String, val person: String?, val competence: String?, val patients: Int, val hygiene: Int,
    val units: List<MonitoringImportUnitResponse>, val issues: List<MonitoringImportIssueResponse>,
    val columns: MonitoringImportColumnsResponse)
data class MonitoringImportUnitCountResponse(val source: String, val created: Int, val updated: Int, val unchanged: Int, val skipped: Int, val filled: Int)
data class MonitoringImportResultResponse(val created: Int, val updated: Int, val unchanged: Int, val skipped: Int, val issues: List<MonitoringImportIssueResponse>,
    val units: List<MonitoringImportUnitCountResponse>, val filled: Int, val columns: MonitoringImportColumnsResponse, val batchId: UUID?)

/** Colunas da planilha (V39). A chave da coluna leva a aba ("M06 TITULO"); o alvo é "06:pergunta" ou "ignore". */
data class MonitoringImportColumnsResponse(val canTeach: Boolean, val unknown: List<MonitoringUnknownColumnResponse>,
    val taught: List<MonitoringTaughtColumnResponse>, val pending: List<MonitoringPendingQuestionResponse>)
data class MonitoringUnknownColumnResponse(val letter: String, val title: String, val key: String, val examples: List<String>, val otherValues: Boolean, val filled: Int)
data class MonitoringTaughtColumnResponse(val letter: String, val title: String, val key: String, val target: String, val targetLabel: String?,
    val ignored: Boolean, val explicit: Boolean, val taughtAt: Instant?, val taughtByName: String?)
data class MonitoringPendingQuestionResponse(val key: String, val label: String, val number: String?, val column: String?, val expected: Boolean)
data class MonitoringColumnAliasResponse(val key: String, val title: String, val target: String, val targetLabel: String?, val ignored: Boolean,
    val taughtById: UUID?, val taughtByName: String, val taughtAt: Instant)

data class MonitoringImportBatchMonthResponse(val competence: String, val created: Int, val updated: Int, val unchanged: Int, val skipped: Int)
data class MonitoringImportBatchResponse(val id: UUID, val fileName: String, val months: List<MonitoringImportBatchMonthResponse>,
    val created: Int, val updated: Int, val unchanged: Int, val skipped: Int, val loadedById: UUID, val loadedByName: String, val loadedAt: Instant,
    val undone: Boolean, val undoneAt: Instant?, val undoneById: UUID?, val undoneByName: String?)
data class MonitoringImportUndoMonthResponse(val competence: String, val deleted: Int, val restored: Int, val kept: Int, val gone: Int)
/**
 * Desfazer (ensaio ou execução). `kept` = ficam como estão: `keptChangedLater` (mudaram depois) + `keptClosedMonth` (mês fechado)
 * + `keptApproved` (unidade já aprovada; o Dashboard já tem esses números). Na tela comum de cargas, `keptApproved` soma em `keptClosedMonth`.
 */
data class MonitoringImportUndoResponse(val batch: MonitoringImportBatchResponse, val executed: Boolean, val deleted: Int, val restored: Int, val kept: Int,
    val keptChangedLater: Int, val keptClosedMonth: Int, val keptApproved: Int, val gone: Int, val months: List<MonitoringImportUndoMonthResponse>,
    val restoredChanges: ImportChangesResponse, val deletedItems: ImportChecklistRefsResponse)
