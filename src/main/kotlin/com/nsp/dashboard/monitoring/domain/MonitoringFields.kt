package com.nsp.dashboard.monitoring.domain

import com.nsp.dashboard.shared.domain.ValidationException
import java.text.Normalizer
import java.time.Instant

data class MonitoringQuestion(
    val key: String, val text: String, val type: String, val percentage: Boolean = false,
    val options: List<String> = emptyList(), val active: Boolean = true, val optional: Boolean = false,
    val group: String? = null, val `when`: List<String>? = null, val locked: Boolean = false,
) {
    fun accepts(value: String) = when (type) {
        "yn" -> value in setOf("SIM", "NÃO", "NÃO SE APLICA")
        "sn" -> value in setOf("SIM", "NÃO")
        "list" -> value in options
        "text" -> value.length <= 4000
        else -> false
    }
    fun visible(answers: Map<String, String>, questions: List<MonitoringQuestion>): Boolean {
        val seen = mutableSetOf<String>()
        fun check(question: MonitoringQuestion): Boolean {
            if (!seen.add(question.key) || !question.active) return false
            val condition = question.`when` ?: return true
            val parent = questions.find { it.key == condition[0] } ?: return false
            return answers[condition[0]] == condition[1] && check(parent)
        }
        return check(this)
    }
}
/**
 * `metas` é o perfil padrão; `neonatal` é o perfil das unidades neonatais (vazio nas versões anteriores à V26).
 * As duas configurações andam na mesma versão: salvar uma delas gera a próxima versão com a outra intacta.
 */
data class MonitoringFields(
    val version: Long, val metas: Map<String, List<MonitoringQuestion>>, val updatedBy: MonitoringUser?, val updatedAt: Instant?,
    val neonatal: Map<String, List<MonitoringQuestion>> = emptyMap(),
) {
    /** Metas de um perfil. Sem configuração neonatal gravada, o neonatal começa como cópia do padrão (com a Meta 7.1 ainda vazia). */
    fun profileMetas(profile: String): Map<String, List<MonitoringQuestion>> =
        if (profile == MonitoringProfiles.neonatal) neonatal.ifEmpty { metas + (MonitoringMetas.careMeta to emptyList()) } else metas
    /** Visão de um perfil: `metas` passa a ser as perguntas dele. Sem configuração neonatal gravada, o perfil neonatal vê o padrão. */
    fun forProfile(profile: String): MonitoringFields =
        if (profile == MonitoringProfiles.neonatal && neonatal.isNotEmpty()) copy(metas = neonatal, neonatal = emptyMap()) else copy(neonatal = emptyMap())
    fun forSector(sectorName: String, competence: String) = forProfile(MonitoringProfiles.of(sectorName, competence))

    /** Retorna a próxima versão sem alterar respostas antigas. Chaves novas são geradas no servidor. */
    fun revise(proposed: Map<String, List<MonitoringQuestion>>, user: MonitoringUser, at: Instant, profile: String = MonitoringProfiles.standard): MonitoringFieldsRevision {
        fun invalid(message: String): Nothing = throw ValidationException("metas", message)
        if (profile !in MonitoringProfiles.all) throw ValidationException("profile", "Perfil inválido")
        val isNeonatal = profile == MonitoringProfiles.neonatal
        val current = profileMetas(profile)
        if (proposed.keys != current.keys) invalid(if (isNeonatal) "Informe somente as metas 01, 02, 03, 06, 07 e 7.1" else "Informe somente as metas 01, 02, 03, 06 e 07")
        val normalized = proposed.mapValues { (meta, questions) ->
            val existing = current.getValue(meta).map { it.key }.toSet()
            val used = existing.toMutableSet()
            questions.map { q ->
                if (q.key in existing) q else {
                    val base = Normalizer.normalize(q.text.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").replace(Regex("[^a-z0-9]+"), "_").trim('_').take(30).ifEmpty { "pergunta" }
                    var key = base; var suffix = 2
                    while (key in used) { val tail = "_${suffix++}"; key = base.take(30-tail.length) + tail }
                    used.add(key); q.copy(key = key)
                }
            }.also { next ->
                if (next.map { it.key }.distinct().size != next.size) invalid("Chave repetida em M$meta")
                val previous = current.getValue(meta)
                if (previous.any { old -> next.none { it.key == old.key } }) invalid("Pergunta nunca é apagada; desative-a")
                next.forEach { q ->
                    val old = previous.find { it.key == q.key }
                    if (!Regex("[a-z0-9_]{1,30}").matches(q.key)) invalid("Chave inválida")
                    if (q.text.length > 160 || q.text.trim().length !in 2..160 || (q.group?.length ?: 0) > 60) invalid("Texto deve ter 2 a 160 caracteres e grupo até 60")
                    if (q.type !in setOf("yn", "sn", "list", "text")) invalid("Tipo inválido")
                    if (q.percentage && q.type !in setOf("yn", "sn")) invalid("Só yn e sn entram no percentual")
                    if (q.type == "list" && (q.options.size !in 2..10 || q.options.distinct().size != q.options.size || q.options.any { it.isBlank() || it.length > 60 || it != it.uppercase() })) invalid("Lista exige 2 a 10 opções distintas em MAIÚSCULAS de até 60 caracteres")
                    if (q.type != "list" && q.options.isNotEmpty()) invalid("Opções somente para listas")
                    if (old?.locked == true && q.copy(text = old.text) != old) invalid("Pergunta travada: só o texto pode mudar")
                    if (q.locked != (old?.locked ?: false)) invalid("Trava não pode ser alterada")
                    q.`when`?.let { condition ->
                        if (condition.size != 2 || condition[1] !in setOf("SIM", "NÃO") || condition[0] == q.key || next.none { it.key == condition[0] && it.type in setOf("yn", "sn") }) invalid("Condição deve apontar para outra pergunta yn/sn da mesma meta")
                        val visited = mutableSetOf(q.key); var current: MonitoringQuestion? = q
                        while (current?.`when` != null) {
                            if (current.`when`.size != 2) invalid("Condição deve conter chave e resposta")
                            val key = current.`when`[0]
                            if (!visited.add(key)) invalid("Condições não podem formar ciclos")
                            current = next.find { it.key == key }
                        }
                    }
                }
            }
        }
        val changes = normalized.flatMap { (meta, next) ->
            val old = current.getValue(meta)
            val label = (if (isNeonatal) "Neonatal · " else "") + "M${MonitoringMetas.display(meta)}"
            next.mapNotNull { q ->
                val before = old.find { it.key == q.key }
                when {
                    before == null -> "$label: nova pergunta \"${q.text}\""
                    before == q -> null
                    before.active && !q.active -> "$label: desativou \"${q.text}\""
                    else -> "$label: alterou \"${q.text}\""
                }
            } + if (old.map { it.key } != next.filter { q -> old.any { it.key == q.key } }.map { it.key }) listOf("$label: mudou a ordem") else emptyList()
        }
        val revised = if (isNeonatal) copy(version = version + 1, neonatal = normalized, updatedBy = user, updatedAt = at)
            else copy(version = version + 1, metas = normalized, updatedBy = user, updatedAt = at)
        return MonitoringFieldsRevision(revised, changes)
    }
    fun questionLabel(field: String): String {
        val parts = field.split('.')
        return when (parts[0]) {
            "answers" -> "Meta ${MonitoringMetas.display(parts[1])} · ${metas[parts[1]]?.find { it.key == parts[2] }?.text ?: parts[2]}"
            "moments" -> MonitoringMetas.momentLabels[parts[1]] ?: field
            "notApplicable" -> "Meta ${MonitoringMetas.display(parts[1])} · Não se aplica a este paciente"
            "name" -> "Nome do paciente"
            "record" -> "Registro"
            "bed" -> "Leito"
            "admissionDate" -> "Data de admissão"
            "monitoringDate" -> "Data do monitoramento"
            "professional" -> "Categoria profissional"
            "shift" -> "Turno"
            "adornment" -> "Usa adorno"
            "technique" -> "Técnica"
            else -> field
        }
    }
}
data class MonitoringFieldsRevision(val fields: MonitoringFields, val changes: List<String>)
