package com.nsp.dashboard.shared.spreadsheet

import java.time.LocalDate
import java.time.format.DateTimeFormatter

/*
 * Antes e depois da carga e do desfazer (23/11/2026, Zezinho): o que muda em cada checklist, para a tela mostrar antes de gravar.
 * É resposta de tela para quem já pode ver os checklists (permissão de carregar). NUNCA vai para auditoria nem para log.
 * Identificação só por iniciais, data, setor/unidade e linha da planilha; nunca nome completo nem registro.
 */

/** Quem é o checklist na lista. `sector`/`sectorLabel`/`unit` só existem na Cirurgia. `date` = AAAA-MM-DD do procedimento ou do parto. */
data class ImportChecklistRef(val initials: String?, val date: String?, val sector: String? = null, val sectorLabel: String? = null,
    val unit: String? = null, val row: Int? = null)

/**
 * Um campo ou pergunta que muda. `before`/`after` já vêm legíveis ("Sim", "Não se aplica", "14/10/2026"); nulo = em branco.
 * `textHidden` = campo de texto livre ou identificador (registro, complemento escrito, nomes das assinaturas): a tela só diz que mudou,
 * `before` e `after` vêm nulos.
 */
data class ImportChangeField(val key: String, val number: String?, val group: String?, val label: String, val before: String?, val after: String?,
    val textHidden: Boolean = false)

data class ImportChangedChecklist(val ref: ImportChecklistRef, val fields: List<ImportChangeField>)

/** Lista cortada em [LIMIT]: `total` é a contagem inteira, `items` os primeiros. */
data class ImportChangeList<T>(val total: Int, val items: List<T>) {
    val truncated get() = total > items.size
    companion object {
        const val LIMIT = 50
        fun <T> none() = ImportChangeList<T>(0,emptyList())
    }
}

/**
 * Junta os itens contando todos e devolve os primeiros [ImportChangeList.LIMIT] NA ORDEM da tela: data, depois linha da planilha,
 * depois iniciais (sem data, sem linha e sem iniciais vão para o fim). A ordem vem antes do corte, senão os 50 mostrados seriam
 * quaisquer 50. O item só é montado para os que ficam (no desfazer, montar lê o registro anterior no banco).
 */
class ImportChangeCollector<T> {
    private val entries = mutableListOf<Pair<ImportChecklistRef, () -> T>>()
    fun add(ref: ImportChecklistRef, item: () -> T) { entries += ref to item }
    fun list() = ImportChangeList(entries.size,entries.sortedWith(compareBy(ORDER) { it.first }).take(ImportChangeList.LIMIT).map { it.second() })
    companion object {
        /** A mesma ordem de `sortedRefs` no frontend (`shared/lib/workbookImport.ts`). */
        val ORDER: Comparator<ImportChecklistRef> = compareBy<ImportChecklistRef,String?>(nullsLast()) { it.date?.ifBlank { null } }
            .thenBy(nullsLast()) { it.row }.thenBy(nullsLast()) { it.initials?.ifBlank { null } }
    }
}

object ImportChangeText {
    private val day = DateTimeFormatter.ofPattern("dd/MM/uuuu")
    fun answer(value: String?): String? = when (value?.trim()?.uppercase()) {
        null, "" -> null
        "SIM" -> "Sim"; "NÃO" -> "Não"; "NÃO SE APLICA" -> "Não se aplica"
        else -> value.trim().lowercase().replaceFirstChar { it.uppercase() }
    }
    /** AAAA-MM-DD → DD/MM/AAAA; o que não for data volta como veio. */
    fun date(value: String?): String? = value?.ifBlank { null }?.let { v -> runCatching { LocalDate.parse(v.take(10)).format(day) }.getOrDefault(v) }
    fun month(competence: String?): String? = competence?.ifBlank { null }?.let { c -> runCatching { MonthConfirmation.text(c) }.getOrDefault(c) }
    fun number(value: Double?): String? = value?.let { java.math.BigDecimal.valueOf(it).stripTrailingZeros().toPlainString().replace('.',',') }
    fun text(value: String?): String? = value?.trim()?.ifEmpty { null }
}

/** Monta a lista de campos só com o que muda de verdade. */
class ImportChangeFields {
    private val fields = mutableListOf<ImportChangeField>()
    fun shown(key: String, label: String, before: String?, after: String?, number: String? = null, group: String? = null) {
        if (before != after) fields += ImportChangeField(key,number,group,label,before,after)
    }
    /** Texto livre ou identificador: compara o conteúdo, mas não o devolve. */
    fun hidden(key: String, label: String, before: Any?, after: Any?, number: String? = null, group: String? = null) {
        if (before != after) fields += ImportChangeField(key,number,group,label,null,null,textHidden = true)
    }
    fun list() = fields.toList()
}
