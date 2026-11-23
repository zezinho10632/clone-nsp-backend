package com.nsp.dashboard.birth.domain

import com.nsp.dashboard.shared.domain.ValidationException
import com.nsp.dashboard.shared.spreadsheet.*
import java.time.Instant
import java.util.UUID

/*
 * Desfazer carga, ensinar coluna e apagar mês do Parto Seguro (23/11/2026, Zezinho; V36). O Parto não tem setor nem mês fechado.
 */

/** O que uma coluna da planilha pode alimentar: as perguntas do catálogo e os campos fixos do Forms (`column` = letra no Forms padrão). */
data class BirthImportTarget(val key: String, val label: String, val column: String)
object BirthImportTargets {
    const val STAMP = "carimbo"; const val NAME = "nome"; const val RECORD = "registro"; const val BIRTH_DATE = "data_parto"
    const val BLOOD_ML = "perda_sanguinea_ml"; const val BLOOD_IC = "perda_sanguinea_ic"
    val fixed = listOf(BirthImportTarget(STAMP,"Carimbo de data/hora","A"), BirthImportTarget(NAME,"Nome completo (vira iniciais)","B"),
        BirthImportTarget(RECORD,"Registro","C"), BirthImportTarget(BIRTH_DATE,"Data do parto","D"))
    val blood = listOf(BirthImportTarget(BLOOD_ML,"Quantificação de perda sanguínea (ml)","AI"), BirthImportTarget(BLOOD_IC,"Quantificação de perda sanguínea (IC)","AJ"))
    val all: List<BirthImportTarget> = fixed + BirthCatalog.questions.map { BirthImportTarget(it.key,it.label,it.column) } + blood
    private val byKey = all.associateBy { it.key }
    fun canonical(key: String): String? = key.takeIf { it in byKey }
    fun label(key: String): String = byKey[key]?.label ?: key
}

enum class BirthImportBatchAction(val code: String) { CREATED("created"), UPDATED("updated");
    companion object { fun of(code: String) = entries.first { it.code == code } } }

data class BirthImportBatchMonth(val competence: String, val created: Int, val updated: Int, val unchanged: Int, val skipped: Int)

data class BirthImportBatch(val id: UUID, val fileName: String, val months: List<BirthImportBatchMonth>,
    val loadedById: UUID, val loadedByName: String, val loadedAt: Instant,
    val undoneAt: Instant? = null, val undoneById: UUID? = null, val undoneByName: String? = null) {
    val created get() = months.sumOf { it.created }
    val updated get() = months.sumOf { it.updated }
    val unchanged get() = months.sumOf { it.unchanged }
    val skipped get() = months.sumOf { it.skipped }
    val undone get() = undoneAt != null
}

/** Checklist que o lote criou ou atualizou; `savedUpdatedAt` = como ficou depois do lote (mudou depois → o desfazer não mexe). */
data class BirthImportBatchItem(val checklistId: String, val action: BirthImportBatchAction, val competence: String, val savedUpdatedAt: Instant)

enum class BirthUndoOutcome { DELETE, RESTORE, KEPT_CHANGED, GONE }

object BirthUndoPolicy {
    fun outcome(item: BirthImportBatchItem, current: BirthChecklist?): BirthUndoOutcome = when {
        current == null -> BirthUndoOutcome.GONE
        current.updatedAt != item.savedUpdatedAt -> BirthUndoOutcome.KEPT_CHANGED
        item.action == BirthImportBatchAction.CREATED -> BirthUndoOutcome.DELETE
        else -> BirthUndoOutcome.RESTORE
    }
}

data class BirthUndoMonth(val competence: String, val deleted: Int, val restored: Int, val kept: Int, val gone: Int)
/** `restoredChanges` = como está hoje → como volta a ficar; `deletedItems` = quem será apagado. Só para a tela, nunca para auditoria. */
data class BirthUndoPlan(val batch: BirthImportBatch, val deleted: Int, val restored: Int, val keptChangedLater: Int, val gone: Int,
    val months: List<BirthUndoMonth>, val executed: Boolean,
    val restoredChanges: ImportChangeList<ImportChangedChecklist> = ImportChangeList.none(),
    val deletedItems: ImportChangeList<ImportChecklistRef> = ImportChangeList.none()) {
    val kept get() = keptChangedLater
}

/**
 * O que muda entre dois estados do mesmo checklist, em texto legível, para a tela do antes e depois. Compara os mesmos campos que a
 * carga usa para decidir "atualizado". Registro e complementos escritos (alergia, jejum, intercorrência…) não são devolvidos: só "mudou".
 */
object BirthChecklistDiff {
    fun ref(c: BirthChecklist, row: Int? = c.row) = ImportChecklistRef(c.initials?.ifBlank { null },c.birthDate,row = row)
    fun fields(before: BirthChecklist, after: BirthChecklist): List<ImportChangeField> = ImportChangeFields().apply {
        shown("competence","Mês",ImportChangeText.month(before.competence),ImportChangeText.month(after.competence))
        shown("birthDate","Data do parto",ImportChangeText.date(before.birthDate),ImportChangeText.date(after.birthDate))
        shown("collectionDate","Data da coleta",ImportChangeText.date(before.collectionDate),ImportChangeText.date(after.collectionDate))
        shown("submittedAt","Carimbo de data/hora",ImportChangeText.text(before.submittedAt),ImportChangeText.text(after.submittedAt))
        shown("initials","Iniciais da paciente",ImportChangeText.text(before.initials),ImportChangeText.text(after.initials))
        hidden("record","Registro",before.record,after.record)
        for (m in BirthCatalog.moments) for (q in m.questions) {
            if (q.type == "multi") shown(q.key,q.label,options(before.multi[q.key]),options(after.multi[q.key]),group = m.acronym)
            else shown(q.key,q.label,ImportChangeText.answer(before.answers[q.key]),ImportChangeText.answer(after.answers[q.key]),group = m.acronym)
            if (q.detail == "qty") shown("${q.key}.detail","${q.label}: ${q.detailLabel ?: "Quantidade"}",
                ImportChangeText.text(before.details[q.key]),ImportChangeText.text(after.details[q.key]),group = m.acronym)
            else if (q.detail != null) hidden("${q.key}.detail","${q.label}: ${q.detailLabel ?: "complemento"}",
                ImportChangeText.text(before.details[q.key]),ImportChangeText.text(after.details[q.key]),group = m.acronym)
        }
        shown("bloodLossMl","Quantificação de perda sanguínea (ml)",ImportChangeText.number(before.bloodLossMl),ImportChangeText.number(after.bloodLossMl))
        shown("bloodLossIc","Quantificação de perda sanguínea (IC)",ImportChangeText.number(before.bloodLossIc),ImportChangeText.number(after.bloodLossIc))
    }.list()
    fun changed(before: BirthChecklist, after: BirthChecklist, row: Int? = after.row) = ImportChangedChecklist(ref(before,row),fields(before,after))
    private fun options(values: List<String>?): String? = values?.takeIf { it.isNotEmpty() }?.joinToString(", ") { ImportChangeText.answer(it) ?: it }
}

data class BirthColumnAlias(val key: String, val target: String, val title: String, val taughtById: UUID?, val taughtByName: String, val taughtAt: Instant)

object BirthCompetence {
    private val competence = Regex("^\\d{4}-(0[1-9]|1[0-2])$")
    fun requireCompetence(value: String): String = value.trim().also { if (!competence.matches(it)) throw ValidationException("competence", "Mês inválido: use AAAA-MM") }
}

/** Contagem do mês pela mesma regra da Central (`BirthFilter` por competência; preenchimento por `BirthRules.fillScore`). */
data class BirthMonthCount(val competence: String, val total: Int, val fromSheet: Int, val fromScreen: Int, val complete: Int, val partial: Int, val blank: Int) {
    companion object {
        fun of(competence: String, rows: List<BirthChecklist>): BirthMonthCount {
            val states = rows.map { BirthRules.fillScore(it).state }
            val sheet = rows.count { it.origin == "planilha" }
            return BirthMonthCount(competence, rows.size, sheet, rows.size - sheet, states.count { it == "completo" }, states.count { it == "parcial" }, states.count { it == "pendente" })
        }
    }
}

data class BirthMonthDeletion(val id: UUID, val competence: String, val deletedById: UUID, val deletedByName: String, val deletedAt: Instant)
