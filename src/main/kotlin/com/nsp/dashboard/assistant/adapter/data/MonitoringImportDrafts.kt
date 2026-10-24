package com.nsp.dashboard.assistant.adapter.data

import com.nsp.dashboard.assistant.usecase.port.AssistantAttachment
import com.nsp.dashboard.assistant.usecase.port.ImportDraft
import com.nsp.dashboard.assistant.usecase.port.ImportDraftPort
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.shared.domain.SameName
import tools.jackson.databind.ObjectMapper
import java.util.UUID

/**
 * Transforma o que a pessoa disse na conversa ("quem lançou foi o Igor", "ENFERMARIA GASTRO é o 2A GASTRO") nas escolhas
 * da ficha de carregamento. Só resolve nomes: o que não achar com certeza volta como pendência, nunca como chute.
 */
class MonitoringImportDrafts(
    private val activeUsers: () -> List<Person>, private val activeSectors: () -> List<Pair<UUID, String>>, private val mapper: ObjectMapper,
) : ImportDraftPort {
    data class Person(val id: UUID, val name: String, val role: Role)

    override fun prepare(attachment: AssistantAttachment, argumentsJson: String): ImportDraft {
        val args = runCatching { mapper.readTree(argumentsJson.ifBlank { "{}" }) }.getOrElse { mapper.createObjectNode() }
        fun text(field: String) = args.path(field).takeIf { it.isString }?.asString()?.trim()?.ifEmpty { null }
        val problems = mutableListOf<String>()
        val people = activeUsers()
        val units = activeSectors()

        val base = attachment.current
        val competence = text("competencia") ?: base?.competence ?: attachment.competence
        if (competence == null || !Regex("^\\d{4}-(0[1-9]|1[0-2])$").matches(competence)) problems += "Falta o mês dos lançamentos (AAAA-MM)."
        val authorText = text("quem_lancou")
        val author = authorText?.let { person(it, people) } ?: if (authorText == null) people.find { it.id == base?.authorId } ?: attachment.person?.let { person(it, people) } else null
        if (author == null) problems += if (authorText == null) "Falta dizer quem lançou a planilha." else "Não achei um usuário ativo chamado \"$authorText\"."

        val chosen = attachment.units.associate { it.source to (base?.units?.get(it.source) ?: it.sectorId?.toString()) }.toMutableMap()
        for ((said, target) in unitChoices(args)) {
            val source = attachment.units.map { it.source }.firstOrNull { SameName.key(it) == SameName.key(said) }
            if (source == null) { problems += "A planilha não tem a unidade \"$said\"."; continue }
            chosen[source] = when {
                SameName.key(target) in setOf("NAO CARREGAR", "NAO CARREGAR AGORA", "PULAR", "SKIP", "DEIXAR DE FORA") -> "skip"
                else -> sector(target, units)?.toString() ?: run { problems += "Não achei a unidade \"$target\" no cadastro."; chosen[source] }
            }
        }
        chosen.filterValues { it == null }.keys.forEach { problems += "Falta escolher a unidade do sistema para \"$it\"." }
        if (chosen.values.none { it != null && it != "skip" }) problems += "Nenhuma unidade escolhida para carregar."

        val collaboratorText = text("colaborador_responsavel")
        val collaborator = collaboratorText?.let { name -> person(name, people.filter { it.role == Role.COLLABORATOR }) }
            ?: if (collaboratorText == null) people.find { it.id == base?.collaboratorId && it.role == Role.COLLABORATOR } else null
        if (collaboratorText != null && collaborator == null) problems += "Não achei um colaborador ativo chamado \"$collaboratorText\"."
        val withoutResponsible = attachment.units.filter { chosen[it.source].let { id -> id != null && id != "skip" } && it.responsibleName == null }
        if (author != null && author.role != Role.COLLABORATOR && withoutResponsible.isNotEmpty() && collaborator == null)
            problems += "${withoutResponsible.joinToString { it.source }} ainda não ${if (withoutResponsible.size == 1) "tem" else "têm"} colaborador neste mês e quem lançou não é colaborador: diga qual colaborador fica responsável."

        val names = units.toMap()
        val summary = buildString {
            append("Ficha preparada (nada foi gravado). Competência: ${competence ?: "?"}. Quem lançou: ${author?.name ?: "?"}.")
            append(" Unidades: ").append(chosen.entries.joinToString("; ") { (source, id) ->
                "$source → ${when (id) { null -> "?"; "skip" -> "não carregar agora"; else -> names[UUID.fromString(id)] ?: id }}" }).append('.')
            collaborator?.let { append(" Colaborador responsável: ${it.name}.") }
            if (problems.isNotEmpty()) append(" Pendências: ").append(problems.joinToString(" "))
            append(" Para gravar, a pessoa confere a ficha e clica em Carregar.")
        }
        return ImportDraft(competence, author?.id, author?.name, chosen.filterValues { it != null }.mapValues { it.value!! },
            collaborator?.id, collaborator?.name, problems, summary)
    }

    /** Aceita {"ENFERMARIA GASTRO": "2A - GASTRO"} ou o texto "ENFERMARIA GASTRO = 2A - GASTRO; EME. PED = não carregar". */
    private fun unitChoices(args: tools.jackson.databind.JsonNode): List<Pair<String, String>> {
        val node = args.path("unidades")
        if (node.isObject) return node.properties().mapNotNull { (key, value) -> value.takeIf { it.isString }?.let { key to it.asString() } }
        val text = node.takeIf { it.isString }?.asString() ?: return emptyList()
        runCatching { mapper.readTree(text) }.getOrNull()?.takeIf { it.isObject }?.let { parsed ->
            return parsed.properties().mapNotNull { (key, value) -> value.takeIf { it.isString }?.let { key to it.asString() } }
        }
        return text.split(';', '\n').mapNotNull { part -> part.split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0].trim() to it[1].trim() } }
            .filter { it.first.isNotEmpty() && it.second.isNotEmpty() }
    }

    /** Nome completo igual; senão, primeiro nome igual (sem acento e sem letra dobrada: "LUDMILLA" = "Ludmila") e único. */
    private fun person(name: String, people: List<Person>): Person? {
        fun first(text: String) = SameName.key(text).split(' ').first().replace(Regex("(.)\\1+"), "$1")
        return people.singleOrNull { SameName.key(it.name) == SameName.key(name) }
            ?: people.filter { first(it.name) == first(name) }.singleOrNull()
    }

    /** Nome igual, ou abreviação de duas palavras ou mais que só serve para uma unidade ("UTI PED"); uma palavra solta não basta. */
    private fun sector(name: String, units: List<Pair<UUID, String>>): UUID? {
        val key = SameName.key(name)
        units.firstOrNull { SameName.key(it.second) == key }?.let { return it.first }
        val words = key.split(' ').filter { it.isNotEmpty() }
        if (words.size < 2) return null
        return units.filter { unit -> words.all { word -> SameName.key(unit.second).split(' ').any { it.startsWith(word) } } }.singleOrNull()?.first
    }
}
