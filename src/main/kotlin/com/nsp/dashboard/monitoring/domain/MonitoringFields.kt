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
data class MonitoringFields(val version: Long, val metas: Map<String, List<MonitoringQuestion>>, val updatedBy: MonitoringUser?, val updatedAt: Instant?) {
    /** Retorna a próxima versão sem alterar respostas antigas. Chaves novas são geradas no servidor. */
    fun revise(proposed: Map<String, List<MonitoringQuestion>>, user: MonitoringUser, at: Instant): MonitoringFieldsRevision {
        fun invalid(message: String): Nothing = throw ValidationException("metas", message)
        if (proposed.keys != MonitoringMetas.patient.toSet()) invalid("Informe somente as metas 01, 02, 03, 06 e 07")
        val normalized = proposed.mapValues { (meta, questions) ->
            val existing = metas.getValue(meta).map { it.key }.toSet()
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
                val previous = metas.getValue(meta)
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
            val old = metas.getValue(meta)
            next.mapNotNull { q ->
                val before = old.find { it.key == q.key }
                when {
                    before == null -> "M$meta: nova pergunta \"${q.text}\""
                    before == q -> null
                    before.active && !q.active -> "M$meta: desativou \"${q.text}\""
                    else -> "M$meta: alterou \"${q.text}\""
                }
            } + if (old.map { it.key } != next.filter { q -> old.any { it.key == q.key } }.map { it.key }) listOf("M$meta: mudou a ordem") else emptyList()
        }
        return MonitoringFieldsRevision(MonitoringFields(version + 1, normalized, user, at), changes)
    }
    fun questionLabel(field: String): String {
        val parts = field.split('.')
        return when (parts[0]) {
            "answers" -> "Meta ${parts[1]} · ${metas[parts[1]]?.find { it.key == parts[2] }?.text ?: parts[2]}"
            "moments" -> MonitoringMetas.momentLabels[parts[1]] ?: field
            "notApplicable" -> "Meta ${parts[1]} · Não se aplica a este paciente"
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
