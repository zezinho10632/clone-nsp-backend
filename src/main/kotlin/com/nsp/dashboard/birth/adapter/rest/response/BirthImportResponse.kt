package com.nsp.dashboard.birth.adapter.rest.response

import com.nsp.dashboard.shared.web.ImportChangesResponse
import com.nsp.dashboard.shared.web.ImportChecklistRefsResponse
import java.time.Instant
import java.util.UUID

/** `batchId` só vem na gravação; `columns` = colunas não reconhecidas, ensinadas e perguntas sem coluna (V36). */
data class BirthImportResponse(val months: List<BirthImportMonthResponse>, val issues: List<BirthImportIssueResponse>,
    val columns: BirthImportColumnsResponse, val batchId: UUID?,
    /** Os checklists que serão atualizados e o que muda em cada um (hoje → planilha); até 50. */
    val changes: ImportChangesResponse)
data class BirthImportMonthResponse(val competence: String, val created: Int, val updated: Int, val unchanged: Int, val skipped: Int)
data class BirthImportIssueResponse(val row: Int, val message: String)

/** `canTeach` = o formato aceita ensinar coluna (sempre true no Parto Seguro). */
data class BirthImportColumnsResponse(val canTeach: Boolean, val unknown: List<BirthUnknownColumnResponse>,
    val taught: List<BirthTaughtColumnResponse>, val pending: List<BirthPendingQuestionResponse>)
/** `examples` só traz respostas conhecidas (SIM, NÃO…); `otherValues` = a coluna tem outro conteúdo, que não é mostrado. */
data class BirthUnknownColumnResponse(val letter: String, val title: String, val key: String, val examples: List<String>, val otherValues: Boolean, val filled: Int)
/** `explicit` = escolhida nesta requisição; senão lembrada de `taughtAt`/`taughtByName`. `target` = chave da pergunta ou "ignore". */
data class BirthTaughtColumnResponse(val letter: String, val title: String, val key: String, val target: String, val targetLabel: String?,
    val ignored: Boolean, val explicit: Boolean, val taughtAt: Instant?, val taughtByName: String?)
/** `number` é sempre nulo no Parto (o Forms não numera as perguntas); `column` = letra no Forms padrão; `expected` = o Forms costuma trazer. */
data class BirthPendingQuestionResponse(val key: String, val label: String, val number: String?, val column: String?, val expected: Boolean)

data class BirthImportBatchMonthResponse(val competence: String, val created: Int, val updated: Int, val unchanged: Int, val skipped: Int)
data class BirthImportBatchResponse(val id: UUID, val fileName: String, val months: List<BirthImportBatchMonthResponse>,
    val created: Int, val updated: Int, val unchanged: Int, val skipped: Int, val loadedById: UUID, val loadedByName: String, val loadedAt: Instant,
    val undone: Boolean, val undoneAt: Instant?, val undoneById: UUID?, val undoneByName: String?)
data class BirthImportUndoMonthResponse(val competence: String, val deleted: Int, val restored: Int, val kept: Int, val gone: Int)
/**
 * Desfazer (ensaio ou execução). `deleted` = criados pela carga e apagados; `restored` = voltam ao que eram; `kept` = ficam como estão
 * (= `keptChangedLater`, mudaram depois da carga; o Parto não tem mês fechado); `gone` = já não existem (mês apagado).
 */
data class BirthImportUndoResponse(val batch: BirthImportBatchResponse, val executed: Boolean, val deleted: Int, val restored: Int, val kept: Int,
    val keptChangedLater: Int, val gone: Int, val months: List<BirthImportUndoMonthResponse>,
    /** `restoredChanges` = hoje → depois de desfazer, dos que voltam ao que eram; `deletedItems` = quem será apagado; até 50 cada. */
    val restoredChanges: ImportChangesResponse, val deletedItems: ImportChecklistRefsResponse)
data class BirthColumnAliasResponse(val key: String, val title: String, val target: String, val targetLabel: String?, val ignored: Boolean,
    val taughtById: UUID?, val taughtByName: String, val taughtAt: Instant)
