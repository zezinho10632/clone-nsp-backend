package com.nsp.dashboard.shared.web

import com.nsp.dashboard.shared.spreadsheet.ImportChangeList
import com.nsp.dashboard.shared.spreadsheet.ImportChangedChecklist
import com.nsp.dashboard.shared.spreadsheet.ImportChecklistRef

/** Identificação do checklist na lista do antes e depois. `sector`, `sectorLabel` e `unit` só vêm na Cirurgia. Nunca nome completo. */
data class ImportChecklistRefResponse(val initials: String?, val date: String?, val sector: String?, val sectorLabel: String?, val unit: String?, val row: Int?)
/** `before`/`after` legíveis (nulo = em branco). `textHidden` = texto livre ou identificador: só se sabe que mudou. */
data class ImportChangeFieldResponse(val key: String, val number: String?, val group: String?, val label: String, val before: String?, val after: String?,
    val textHidden: Boolean)
data class ImportChangedChecklistResponse(val initials: String?, val date: String?, val sector: String?, val sectorLabel: String?, val unit: String?, val row: Int?,
    val fields: List<ImportChangeFieldResponse>)
/** `total` = quantos são; `items` = os primeiros (até 50); `truncated` = há mais do que os mostrados. */
data class ImportChangesResponse(val total: Int, val truncated: Boolean, val items: List<ImportChangedChecklistResponse>)
data class ImportChecklistRefsResponse(val total: Int, val truncated: Boolean, val items: List<ImportChecklistRefResponse>)

object ImportChangesMapper {
    fun ref(r: ImportChecklistRef) = ImportChecklistRefResponse(r.initials,r.date,r.sector,r.sectorLabel,r.unit,r.row)
    fun changes(l: ImportChangeList<ImportChangedChecklist>) = ImportChangesResponse(l.total,l.truncated,l.items.map { c ->
        ImportChangedChecklistResponse(c.ref.initials,c.ref.date,c.ref.sector,c.ref.sectorLabel,c.ref.unit,c.ref.row,
            c.fields.map { ImportChangeFieldResponse(it.key,it.number,it.group,it.label,it.before,it.after,it.textHidden) }) })
    fun refs(l: ImportChangeList<ImportChecklistRef>) = ImportChecklistRefsResponse(l.total,l.truncated,l.items.map(::ref))
}
