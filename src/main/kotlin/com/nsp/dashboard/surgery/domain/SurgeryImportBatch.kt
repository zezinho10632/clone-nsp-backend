package com.nsp.dashboard.surgery.domain

import com.nsp.dashboard.shared.domain.ValidationException
import com.nsp.dashboard.shared.spreadsheet.*
import java.time.Instant
import java.util.UUID

/*
 * Desfazer carga, ensinar coluna e apagar mês da Cirurgia Segura (23/11/2026, Zezinho; V36).
 */

/** Perguntas do Google Forms pelo número do cabeçalho. As perguntas 1, 13 e 26 alimentam vários itens do catálogo. */
object SurgeryFormsQuestions {
    val groups: Map<String, List<String>> = linkedMapOf(
        "1" to listOf("nome","sitio","procedimento"), "2" to listOf("termo_cir"), "2.1" to listOf("termo_anest"), "3" to listOf("lateralidade"),
        "4" to listOf("alergia"), "5" to listOf("materiais"), "6" to listOf("atb_necessidade"), "7" to listOf("monitorizacao"),
        "8" to listOf("perda_sangue"), "9" to listOf("reserva_sangue"), "10" to listOf("reserva_uti"), "11" to listOf("tev"),
        "12" to listOf("hipotermia"), "12.1" to listOf("aquecedor"), "13" to listOf("equipe","to_sitio","to_procedimento"),
        "14" to listOf("atb_60"), "15" to listOf("esterilizacao"), "16" to listOf("cont_compressas"), "17" to listOf("cont_instrumentais"),
        "18" to listOf("cont_perfuro"), "19" to listOf("proc_realizado"), "20" to listOf("so_compressas"), "21" to listOf("so_instrumentais"),
        "22" to listOf("so_perfuro"), "23" to listOf("biopsia"), "24" to listOf("problema_equip"), "25" to listOf("intercorrencia"),
        "26" to listOf("cuidados_cir","cuidados_anest"))
    /** As assinaturas vêm do texto das colunas ASSINATURA 1..4 (decisão de 09/11): não são alvo de coluna ensinada. */
    private val derived = setOf("ass_condutor","ass_anestesista","ass_cirurgiao","ass_enfermeira")
    /** Perguntas que o leitor do Forms lê (colunas numeradas e assinaturas). Coluna ensinada não entra: a carga marca a ausência no próprio checklist. */
    val keys: Set<String> = groups.values.flatten().toSet() + derived
    private val groupOf: Map<String, String> = groups.flatMap { (n, keys) -> keys.map { it to n } }.toMap()

    /** Alvo canônico de uma coluna ensinada: a 1ª chave do grupo do Forms, ou a própria chave do catálogo; nulo se não vale. */
    fun canonical(key: String): String? = groupOf[key]?.let { groups.getValue(it).first() }
        ?: key.takeIf { k -> SurgeryCatalog.questions.any { it.key == k } && k !in derived }
    fun keys(target: String): List<String> = groupOf[target]?.let(groups::getValue) ?: listOf(target)
    fun number(target: String): String? = groupOf[target]
    fun label(target: String): String = keys(target).joinToString(" / ") { k -> SurgeryCatalog.questions.first { it.key == k }.label }
    /** Todos os alvos que uma coluna pode receber, na ordem do catálogo. */
    val targets: List<String> get() = SurgeryCatalog.questions.mapNotNull { canonical(it.key) }.distinct()
}

/** Perguntas que o leitor da planilha anual lê (as de `PoiSurgeryAnnualSheetReader.LAYOUT`; um teste confere). */
object SurgeryAnnualQuestions {
    val keys: Set<String> = setOf("ignorado","termo_cir","termo_anest","sitio","procedimento","lateralidade","alergia","acesso","materiais","opme","atb_necessidade",
        "equip_anest","monitorizacao","medicacoes","vad","vad_equip","perda_sangue","reserva_sangue","reserva_uti","leito","tev","hipotermia","aquecedor",
        "equipe","to_sitio","to_procedimento","atb_60","esterilizacao","cont_compressas","cont_instrumentais","cont_perfuro",
        "proc_realizado","so_compressas","so_instrumentais","so_perfuro","biopsia","biopsia_id","problema_equip","intercorrencia","cuidados_cir","cuidados_anest",
        "ass_condutor","ass_anestesista","ass_cirurgiao","ass_enfermeira")
}

enum class SurgeryImportBatchAction(val code: String) { CREATED("created"), UPDATED("updated");
    companion object { fun of(code: String) = entries.first { it.code == code } } }

data class SurgeryImportBatchMonth(val competence: String, val created: Int, val updated: Int, val unchanged: Int, val skipped: Int)

/** Uma carga gravada (nunca o ensaio). `sector` = filtro escolhido na carga (nulo = todos). */
data class SurgeryImportBatch(val id: UUID, val fileName: String, val sector: String?, val months: List<SurgeryImportBatchMonth>,
    val loadedById: UUID, val loadedByName: String, val loadedAt: Instant,
    val undoneAt: Instant? = null, val undoneById: UUID? = null, val undoneByName: String? = null) {
    val created get() = months.sumOf { it.created }
    val updated get() = months.sumOf { it.updated }
    val unchanged get() = months.sumOf { it.unchanged }
    val skipped get() = months.sumOf { it.skipped }
    val undone get() = undoneAt != null
}

/**
 * Checklist que o lote criou ou atualizou. `savedUpdatedAt` é o `updated_at` que ele ficou depois da gravação do lote: se mudou depois
 * (corrigido na tela ou outra carga), o desfazer o deixa como está. `previous*` vêm do registro anterior guardado (só nos atualizados).
 */
data class SurgeryImportBatchItem(val checklistId: String, val action: SurgeryImportBatchAction, val competence: String, val savedUpdatedAt: Instant,
    val previousCompetence: String? = null, val previousSector: String? = null)

enum class SurgeryUndoOutcome { DELETE, RESTORE, KEPT_CHANGED, KEPT_CLOSED, GONE }

object SurgeryUndoPolicy {
    /** `closed` = algum mês envolvido (o atual do checklist ou, no atualizado, o anterior) está fechado; mesma regra da carga. */
    fun outcome(item: SurgeryImportBatchItem, current: SurgeryChecklist?, closed: Boolean): SurgeryUndoOutcome = when {
        current == null -> SurgeryUndoOutcome.GONE
        current.updatedAt != item.savedUpdatedAt -> SurgeryUndoOutcome.KEPT_CHANGED
        closed -> SurgeryUndoOutcome.KEPT_CLOSED
        item.action == SurgeryImportBatchAction.CREATED -> SurgeryUndoOutcome.DELETE
        else -> SurgeryUndoOutcome.RESTORE
    }
}

data class SurgeryUndoMonth(val competence: String, val deleted: Int, val restored: Int, val kept: Int, val gone: Int)
/** `restoredChanges` = como está hoje → como volta a ficar; `deletedItems` = quem será apagado. Só para a tela, nunca para auditoria. */
data class SurgeryUndoPlan(val batch: SurgeryImportBatch, val deleted: Int, val restored: Int, val keptChangedLater: Int, val keptClosedMonth: Int,
    val gone: Int, val months: List<SurgeryUndoMonth>, val executed: Boolean,
    val restoredChanges: ImportChangeList<ImportChangedChecklist> = ImportChangeList.none(),
    val deletedItems: ImportChangeList<ImportChecklistRef> = ImportChangeList.none()) {
    val kept get() = keptChangedLater + keptClosedMonth
}

/**
 * O que muda entre dois estados do mesmo checklist, em texto legível, para a tela do antes e depois. Compara os mesmos campos que a
 * carga usa para decidir "atualizado". Registro, datas inválidas e nomes das assinaturas não são devolvidos: só "mudou".
 */
object SurgeryChecklistDiff {
    /** `row` = linha da planilha (a do arquivo que está sendo carregado, quando houver). */
    fun ref(c: SurgeryChecklist, row: Int? = c.row) = ImportChecklistRef(c.initials?.ifBlank { null },c.procedureDate,c.sector,
        c.sector?.let(SurgeryCatalog.sectors::get),c.unit?.ifBlank { null },row)
    fun fields(before: SurgeryChecklist, after: SurgeryChecklist): List<ImportChangeField> = ImportChangeFields().apply {
        shown("competence","Mês",ImportChangeText.month(before.competence),ImportChangeText.month(after.competence))
        shown("sector","Setor",before.sector?.let { SurgeryCatalog.sectors[it] ?: it },after.sector?.let { SurgeryCatalog.sectors[it] ?: it })
        shown("unit","Unidade de origem",ImportChangeText.text(before.unit),ImportChangeText.text(after.unit))
        shown("procedureDate","Data do procedimento",ImportChangeText.date(before.procedureDate),ImportChangeText.date(after.procedureDate))
        shown("admissionDate","Data da admissão",ImportChangeText.date(before.admissionDate),ImportChangeText.date(after.admissionDate))
        shown("collectionDate","Data da coleta",ImportChangeText.date(before.collectionDate),ImportChangeText.date(after.collectionDate))
        shown("initials","Iniciais do paciente",ImportChangeText.text(before.initials),ImportChangeText.text(after.initials))
        hidden("record","Registro",before.record,after.record)
        for (m in SurgeryCatalog.moments) for (q in m.questions)
            shown(q.key,q.label,ImportChangeText.answer(before.answers[q.key]),ImportChangeText.answer(after.answers[q.key]),SurgeryFormsQuestions.number(q.key),m.acronym)
        hidden("invalidDates","Datas que a planilha trouxe erradas",before.invalidDates,after.invalidDates)
        hidden("collaborators","Nomes das assinaturas",before.collaborators,after.collaborators)
    }.list()
    fun changed(before: SurgeryChecklist, after: SurgeryChecklist, row: Int? = after.row) = ImportChangedChecklist(ref(before,row),fields(before,after))
}

/** Coluna ensinada (chave normalizada do título → alvo ou "ignore"). */
data class SurgeryColumnAlias(val key: String, val target: String, val title: String, val taughtById: UUID?, val taughtByName: String, val taughtAt: Instant)

object SurgeryCompetence {
    private val competence = Regex("^\\d{4}-(0[1-9]|1[0-2])$")
    fun requireCompetence(value: String): String = value.trim().also { if (!competence.matches(it)) throw ValidationException("competence", "Mês inválido: use AAAA-MM") }
    /** Setor do apagar mês: HH, CC ou nulo (o mês inteiro, como "Todos" na Central). */
    fun sector(value: String?): String? {
        val s = value?.trim()?.uppercase()?.ifEmpty { null }?.takeIf { it != "ALL" } ?: return null
        if (s !in SurgeryCatalog.sectors) throw ValidationException("sector", "Setor inválido: use HH ou CC")
        return s
    }
}

/** Contagem do mês pela mesma regra da Central (`SurgeryFilter` + `SurgeryRules.isComplete`). */
data class SurgeryMonthCount(val competence: String, val sector: String?, val total: Int, val fromSheet: Int, val fromScreen: Int,
    val complete: Int, val inProgress: Int, val hh: Int, val cc: Int) {
    companion object {
        fun of(competence: String, sector: String?, rows: List<SurgeryChecklist>): SurgeryMonthCount {
            val complete = rows.count(SurgeryRules::isComplete)
            val sheet = rows.count { it.origin == "planilha" }
            return SurgeryMonthCount(competence, sector, rows.size, sheet, rows.size - sheet, complete, rows.size - complete,
                rows.count { it.sector == "HH" }, rows.count { it.sector == "CC" })
        }
    }
}

/** Cópia guardada antes de apagar um mês (para recuperação manual; não há tela para restaurar). */
data class SurgeryMonthDeletion(val id: UUID, val competence: String, val sector: String?, val deletedById: UUID, val deletedByName: String, val deletedAt: Instant)
