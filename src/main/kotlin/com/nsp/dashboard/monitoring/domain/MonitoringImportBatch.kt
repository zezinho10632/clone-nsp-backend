package com.nsp.dashboard.monitoring.domain

import com.nsp.dashboard.shared.spreadsheet.IGNORE_COLUMN
import com.nsp.dashboard.shared.spreadsheet.ImportColumnsReading
import com.nsp.dashboard.shared.spreadsheet.ImportChangeList
import com.nsp.dashboard.shared.spreadsheet.ImportChangedChecklist
import com.nsp.dashboard.shared.spreadsheet.ImportChecklistRef
import java.time.Instant
import java.util.UUID

/*
 * Cargas feitas, desfazer e ensinar coluna da planilha do tablet (01/12/2026; V39). Mesmo desenho da Cirurgia e do Parto (V36):
 * cada carga gravada cria um lote com o que criou e o que atualizou (com o registro anterior), e desfazer devolve só o que ninguém mexeu depois.
 */

enum class MonitoringImportBatchAction(val code: String) { CREATED("created"), UPDATED("updated");
    companion object { fun of(code: String) = entries.first { it.code == code } } }

data class MonitoringImportBatchMonth(val competence: String, val created: Int, val updated: Int, val unchanged: Int, val skipped: Int)

/** Uma carga gravada (nunca o ensaio). */
data class MonitoringImportBatch(val id: UUID, val fileName: String, val months: List<MonitoringImportBatchMonth>,
    val loadedById: UUID, val loadedByName: String, val loadedAt: Instant,
    val undoneAt: Instant? = null, val undoneById: UUID? = null, val undoneByName: String? = null) {
    val created get() = months.sumOf { it.created }
    val updated get() = months.sumOf { it.updated }
    val unchanged get() = months.sumOf { it.unchanged }
    val skipped get() = months.sumOf { it.skipped }
    val undone get() = undoneAt != null
}

/** Lançamento que o lote criou ou atualizou. `savedUpdatedAt` = `updatedAt` que ele ficou ao fim da carga: se mudou, alguém mexeu depois. */
data class MonitoringImportBatchItem(val entryId: UUID, val action: MonitoringImportBatchAction, val competence: String, val sectorId: UUID, val savedUpdatedAt: Instant)

enum class MonitoringUndoOutcome { DELETE, RESTORE, KEPT_CHANGED, KEPT_CLOSED, KEPT_APPROVED, GONE }

object MonitoringUndoPolicy {
    /**
     * Os 4 casos do desfazer: criado → apagado; atualizado → volta ao anterior; mudou depois na tela → fica; mês fechado ou unidade já aprovada → fica
     * (a aprovação já levou os números ao Dashboard; desfazer em silêncio mudaria o que a diretoria viu). Lançamento que não existe mais só é contado.
     */
    fun outcome(item: MonitoringImportBatchItem, current: MonitoringEntry?, closed: Boolean, approved: Boolean): MonitoringUndoOutcome = when {
        current == null -> MonitoringUndoOutcome.GONE
        current.updatedAt != item.savedUpdatedAt -> MonitoringUndoOutcome.KEPT_CHANGED
        closed -> MonitoringUndoOutcome.KEPT_CLOSED
        approved -> MonitoringUndoOutcome.KEPT_APPROVED
        item.action == MonitoringImportBatchAction.CREATED -> MonitoringUndoOutcome.DELETE
        else -> MonitoringUndoOutcome.RESTORE
    }
}

data class MonitoringUndoMonth(val competence: String, val deleted: Int, val restored: Int, val kept: Int, val gone: Int)
/** `keptApproved` = unidade já aprovada: o lançamento fica e a tela avisa. `restoredChanges`/`deletedItems` só para a tela, nunca para auditoria. */
data class MonitoringUndoPlan(val batch: MonitoringImportBatch, val deleted: Int, val restored: Int, val keptChangedLater: Int, val keptClosedMonth: Int,
    val keptApproved: Int, val gone: Int, val months: List<MonitoringUndoMonth>, val executed: Boolean,
    val restoredChanges: ImportChangeList<ImportChangedChecklist> = ImportChangeList.none(),
    val deletedItems: ImportChangeList<ImportChecklistRef> = ImportChangeList.none()) {
    val kept get() = keptChangedLater + keptClosedMonth + keptApproved
}

/** Coluna ensinada (chave "M06 TITULO" → alvo "06:pergunta" ou "ignore"). */
data class MonitoringColumnAlias(val key: String, val target: String, val title: String, val taughtById: UUID?, val taughtByName: String, val taughtAt: Instant)

/**
 * Alvo de uma coluna ensinada: `NN:pergunta` (a mesma chave de pergunta existe em várias metas, e o perfil neonatal tem perguntas próprias).
 * A chave da coluna leva a meta da aba: "ORIENTACAO" na META 06 e na META 07 são duas escolhas.
 */
object MonitoringColumnTargets {
    fun key(meta: String, titleKey: String) = "M$meta $titleKey"
    fun target(meta: String, question: String) = "$meta:$question"
    fun metaOf(target: String) = target.substringBefore(':')
    fun questionOf(target: String) = target.substringAfter(':')
    /** Metas cujas colunas podem ser ensinadas: as de paciente e a 7.1 (a Meta 05 tem estrutura fixa). */
    val metas get() = MonitoringMetas.patient + MonitoringMetas.careMeta
    /** Perguntas que uma coluna pode receber (todas as dos perfis, menos a derivada `infusao`), na ordem das metas. */
    fun questions(fields: MonitoringFields): List<Pair<String, MonitoringQuestion>> = metas.flatMap { meta ->
        MonitoringProfiles.all.flatMap { profile -> fields.forProfile(profile).metas[meta].orEmpty().map { meta to it } }
    }.distinctBy { (meta, q) -> meta to q.key }.filter { (_, q) -> q.key != "infusao" }
    fun canonical(fields: MonitoringFields, target: String): String? =
        target.takeIf { ':' in it && questions(fields).any { (meta, q) -> meta == metaOf(it) && q.key == questionOf(it) } }
    /** Texto das perguntas dos alvos que a leitura menciona (ensinados agora ou lembrados). */
    fun labels(fields: MonitoringFields, columns: ImportColumnsReading): Map<String, String> =
        columns.taught.map { it.target }.filter { it != IGNORE_COLUMN }.distinct().associateWith { label(fields, it) }
    fun label(fields: MonitoringFields, target: String): String {
        val q = questions(fields).firstOrNull { (meta, q) -> meta == metaOf(target) && q.key == questionOf(target) }?.second
        return "Meta ${MonitoringMetas.display(metaOf(target))} · ${q?.text ?: questionOf(target)}"
    }
}
