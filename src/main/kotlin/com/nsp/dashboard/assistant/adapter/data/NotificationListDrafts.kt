package com.nsp.dashboard.assistant.adapter.data

import com.nsp.dashboard.assistant.usecase.port.NotificationListAttachment
import com.nsp.dashboard.assistant.usecase.port.NotificationListDraft
import com.nsp.dashboard.assistant.usecase.port.NotificationListDraftPort
import com.nsp.dashboard.shared.domain.SameName
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper
import java.util.UUID

/**
 * Ficha da lista de notificações a partir da conversa ("o 2 A é a oncohemato", "SEM INFORMAÇÃO fica de fora", "pode
 * carregar as descrições"). Só resolve nomes: o que não achar com certeza volta como pendência, nunca como chute.
 */
class NotificationListDrafts(
    private val sectors: () -> List<Pair<UUID, String>>, private val categories: () -> List<Pair<UUID, String>>,
    private val classifications: () -> List<Pair<UUID, String>>, private val mapper: ObjectMapper,
) : NotificationListDraftPort {
    override fun prepare(attachment: NotificationListAttachment, argumentsJson: String): NotificationListDraft {
        val args = runCatching { mapper.readTree(argumentsJson.ifBlank { "{}" }) }.getOrElse { mapper.createObjectNode() }
        val problems = mutableListOf<String>()
        val base = attachment.current

        val said = args.path("ano").let { if (it.isNumber) it.asInt() else it.takeIf { n -> n.isString }?.asString()?.trim()?.toIntOrNull() }
        if (args.path("ano").let { !it.isMissingNode && !it.isNull } && said == null) problems += "Não entendi o ano \"${args.path("ano").asString()}\"."
        val year = said ?: base?.year ?: attachment.year
        if (year == null || year !in 2000..2100) problems += "Falta o ano das notificações."

        val unitCatalog = sectors()
        val units = attachment.units.associate { it.source to (base?.units?.get(it.source) ?: it.sectorId?.toString()) }.toMutableMap()
        for ((name, target) in pairs(args.path("unidades"))) {
            val unit = attachment.units.firstOrNull { SameName.key(it.source) == SameName.key(name) }
            if (unit == null) { problems += "A planilha não tem a unidade \"$name\"."; continue }
            units[unit.source] = if (skip(target)) "skip"
                else resolve(target, unitCatalog, unit.candidates)?.toString() ?: run { problems += "Não achei a unidade \"$target\" no cadastro."; units[unit.source] }
        }
        attachment.units.filter { units[it.source] == null }.forEach { unit ->
            problems += "Falta escolher a unidade do sistema para \"${unit.source}\" (${unit.rows} notificações)" +
                (unit.hint?.let { ". Pela regra do sistema antigo seria $it" } ?: "") +
                (if (unit.candidates.isNotEmpty()) "; candidatas: ${unit.candidates.joinToString(", ")}." else ".")
        }
        if (attachment.units.isNotEmpty() && units.values.none { it != null && it != "skip" }) problems += "Nenhuma unidade escolhida para carregar."

        fun names(items: List<com.nsp.dashboard.assistant.usecase.port.NotificationListName>, current: Map<String, String>?, node: JsonNode,
            catalog: List<Pair<UUID, String>>, label: String): Map<String, String> {
            val chosen = items.associate { it.source to (current?.get(it.source) ?: it.targetId?.toString()) }.toMutableMap()
            for ((name, target) in pairs(node)) {
                val item = items.firstOrNull { SameName.key(it.source) == SameName.key(name) }
                if (item == null) { problems += "A planilha não tem a $label \"$name\"."; continue }
                chosen[item.source] = if (skip(target)) "skip"
                    else resolve(target, catalog, item.suggestions)?.toString() ?: run { problems += "Não achei a $label \"$target\" no cadastro."; chosen[item.source] }
            }
            items.filter { chosen[it.source] == null }.forEach {
                problems += "A $label \"${it.source}\" (${it.rows} notificações) não está no cadastro" +
                    (if (it.suggestions.isEmpty()) "" else "; parecida: ${it.suggestions.joinToString(" ou ")}") + ". Escolha uma ou deixe de fora."
            }
            return chosen.filterValues { it != null }.mapValues { it.value!! }
        }
        val categoryChoices = names(attachment.categories, base?.categories, args.path("categorias"), categories(), "categoria")
        val classificationChoices = names(attachment.classifications, base?.classifications, args.path("classificacoes"), classifications(), "classificação")

        val descriptionText = args.path("descricoes").takeIf { it.isString }?.asString()?.let(SameName::key)
        val descriptions = when {
            attachment.descriptions == 0 -> false
            descriptionText == null -> base?.descriptions
            descriptionText.startsWith("NAO") || skip(descriptionText) -> false
            descriptionText.startsWith("SIM") || descriptionText.startsWith("CARREGA") || descriptionText.startsWith("ENTRA") -> true
            else -> { problems += "Não entendi se as descrições entram."; base?.descriptions }
        }
        if (descriptions == null) problems += "Falta dizer se as descrições entram (${attachment.descriptions} descrições diferentes)."

        val unitNames = unitCatalog.toMap()
        val summary = buildString {
            append("Ficha da lista de notificações preparada (nada foi gravado). Ano: ${year ?: "?"}. Unidades: ")
            append(units.entries.joinToString("; ") { (source, id) -> "$source → ${when (id) { null -> "?"; "skip" -> "não carregar"; else -> unitNames[UUID.fromString(id)] ?: id }}" })
            append(". Descrições: ${when (descriptions) { true -> "entram"; false -> "não entram"; null -> "?" }}.")
            if (problems.isNotEmpty()) append(" Pendências: ").append(problems.joinToString(" "))
            append(" Para gravar, a pessoa confere a ficha e clica em Carregar.")
        }
        return NotificationListDraft(year, units.filterValues { it != null }.mapValues { it.value!! }, categoryChoices, classificationChoices,
            descriptions, problems, summary)
    }

    private fun skip(text: String) = SameName.key(text).let { key ->
        key in setOf("SKIP", "PULAR", "NAO CARREGAR", "NAO CARREGAR AGORA", "DEIXAR DE FORA", "DE FORA", "FORA", "NAO ENTRA", "NAO") || key.startsWith("NAO ENTRA") || key.startsWith("DEIXA")
    }

    /**
     * Nome igual no cadastro; senão, entre as candidatas que a prévia trouxe ("2 A" → GASTRO ou ONCOHEMATO), a única que tem
     * todas as palavras ditas ("oncohemato"); senão, abreviação de duas palavras ou mais que só serve para um item.
     */
    private fun resolve(name: String, catalog: List<Pair<UUID, String>>, candidates: List<String>): UUID? {
        val key = SameName.key(name)
        catalog.firstOrNull { SameName.key(it.second) == key }?.let { return it.first }
        val words = key.split(' ').filter { it.isNotEmpty() }
        fun fits(option: String) = words.isNotEmpty() && words.all { word -> SameName.key(option).split(' ').any { it.startsWith(word) } }
        candidates.filter(::fits).singleOrNull()?.let { picked -> catalog.firstOrNull { it.second == picked }?.let { return it.first } }
        if (words.size < 2) return null
        return catalog.filter { fits(it.second) }.singleOrNull()?.first
    }

    /** Aceita {"2 A": "2A ONCOHEMATO"} ou o texto "2 A = 2A ONCOHEMATO; SEM INFORMAÇÃO = não entra". */
    private fun pairs(node: JsonNode): List<Pair<String, String>> {
        if (node.isObject) return node.properties().mapNotNull { (key, value) -> value.takeIf { it.isString }?.let { key to it.asString() } }
        val text = node.takeIf { it.isString }?.asString() ?: return emptyList()
        runCatching { mapper.readTree(text) }.getOrNull()?.takeIf { it.isObject }?.let { parsed ->
            return parsed.properties().mapNotNull { (key, value) -> value.takeIf { it.isString }?.let { key to it.asString() } }
        }
        return text.split(';', '\n').mapNotNull { part -> part.split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0].trim() to it[1].trim() } }
            .filter { it.first.isNotEmpty() && it.second.isNotEmpty() }
    }
}
