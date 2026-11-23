package com.nsp.dashboard.surgery.adapter.rest.response

import com.nsp.dashboard.shared.web.ImportChangesResponse
import com.nsp.dashboard.shared.web.ImportChecklistRefsResponse
import java.time.Instant
import java.util.UUID

/** `batchId` só vem na gravação; `columns` = colunas não reconhecidas, ensinadas e perguntas sem coluna (V36). */
data class SurgeryImportResponse(val months: List<SurgeryImportMonthResponse>, val issues: List<SurgeryImportIssueResponse>, val sectors: List<SurgeryImportSectorResponse>,
    val columns: SurgeryImportColumnsResponse, val batchId: UUID?,
    /** Os checklists que serão atualizados e o que muda em cada um (hoje → planilha); até 50. */
    val changes: ImportChangesResponse)
data class SurgeryImportMonthResponse(val competence: String, val created: Int, val updated: Int, val unchanged: Int, val skipped: Int)
data class SurgeryImportIssueResponse(val row: Int, val message: String)
/** Linhas válidas da planilha por setor (antes do filtro), para a tela oferecer a escolha. */
data class SurgeryImportSectorResponse(val sector: String, val label: String, val rows: Int)

/** `canTeach` = o formato aceita ensinar coluna (só o Google Forms; a planilha anual só lista as desconhecidas). */
data class SurgeryImportColumnsResponse(val canTeach: Boolean, val unknown: List<SurgeryUnknownColumnResponse>,
    val taught: List<SurgeryTaughtColumnResponse>, val pending: List<SurgeryPendingQuestionResponse>)
/** `examples` só traz respostas conhecidas (SIM, NÃO…); `otherValues` = a coluna tem outro conteúdo, que não é mostrado. */
data class SurgeryUnknownColumnResponse(val letter: String, val title: String, val key: String, val examples: List<String>, val otherValues: Boolean, val filled: Int)
/** `explicit` = escolhida nesta requisição; senão lembrada de `taughtAt`/`taughtByName`. `target` = chave da pergunta ou "ignore". */
data class SurgeryTaughtColumnResponse(val letter: String, val title: String, val key: String, val target: String, val targetLabel: String?,
    val ignored: Boolean, val explicit: Boolean, val taughtAt: Instant?, val taughtByName: String?)
/** `number` = número da pergunta no Google Forms (nulo = item do catálogo que o Forms não tem); `expected` = o Forms costuma trazer. */
data class SurgeryPendingQuestionResponse(val key: String, val label: String, val number: String?, val column: String?, val expected: Boolean)

data class SurgeryImportBatchMonthResponse(val competence: String, val created: Int, val updated: Int, val unchanged: Int, val skipped: Int)
data class SurgeryImportBatchResponse(val id: UUID, val fileName: String, val sector: String?, val sectorLabel: String?, val months: List<SurgeryImportBatchMonthResponse>,
    val created: Int, val updated: Int, val unchanged: Int, val skipped: Int, val loadedById: UUID, val loadedByName: String, val loadedAt: Instant,
    val undone: Boolean, val undoneAt: Instant?, val undoneById: UUID?, val undoneByName: String?)
data class SurgeryImportUndoMonthResponse(val competence: String, val deleted: Int, val restored: Int, val kept: Int, val gone: Int)
/**
 * Desfazer (ensaio ou execução). `deleted` = criados pela carga e apagados; `restored` = voltam ao que eram; `kept` = ficam como estão
 * (`keptChangedLater` mudaram depois da carga + `keptClosedMonth` em mês fechado); `gone` = já não existem (mês apagado).
 */
data class SurgeryImportUndoResponse(val batch: SurgeryImportBatchResponse, val executed: Boolean, val deleted: Int, val restored: Int, val kept: Int,
    val keptChangedLater: Int, val keptClosedMonth: Int, val gone: Int, val months: List<SurgeryImportUndoMonthResponse>,
    /** `restoredChanges` = hoje → depois de desfazer, dos que voltam ao que eram; `deletedItems` = quem será apagado; até 50 cada. */
    val restoredChanges: ImportChangesResponse, val deletedItems: ImportChecklistRefsResponse)
data class SurgeryColumnAliasResponse(val key: String, val title: String, val target: String, val targetLabel: String?, val ignored: Boolean,
    val taughtById: UUID?, val taughtByName: String, val taughtAt: Instant)
