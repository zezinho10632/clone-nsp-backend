package com.nsp.dashboard.shared.spreadsheet

import com.nsp.dashboard.shared.domain.ValidationException
import java.text.Normalizer
import java.time.Instant
import java.util.Locale

/*
 * "Ensinar coluna" nas cargas de planilha (23/11/2026, Zezinho; Cirurgia Segura e Parto Seguro). Cada contexto guarda as
 * próprias escolhas; aqui fica só a parte técnica comum: a chave do título, a amostra segura de valores e a regra
 * "uma pergunta recebe no máximo uma coluna". Nada aqui conhece pergunta de Cirurgia ou de Parto.
 */

/** Alvo especial: a coluna é conhecida e deve ser deixada de fora, sem aviso. */
const val IGNORE_COLUMN = "ignore"

/** Chave do título da coluna: sem acento e sem caixa; tudo o que não é letra ou dígito vira um espaço (segura em URL). */
object ImportColumnKey {
    fun of(title: String): String = Normalizer.normalize(title, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
        .uppercase(Locale.ROOT).replace(Regex("[^A-Z0-9]+"), " ").trim().take(300)
}

/** Letra da coluna do Excel (0 → A, 26 → AA). */
fun columnLetter(index: Int): String {
    var n = index + 1; val sb = StringBuilder()
    while (n > 0) { val rem = (n - 1) % 26; sb.insert(0, 'A' + rem); n = (n - 1) / 26 }
    return sb.toString()
}

/** Coluna com título que a leitura não ligou a nenhuma pergunta. `examples` só traz respostas conhecidas (nunca dado de paciente). */
data class UnknownImportColumn(val letter: String, val title: String, val key: String, val examples: List<String>, val otherValues: Boolean, val filled: Int)
/** Coluna ligada a uma pergunta (ou ignorada) por escolha da pessoa: agora (`explicit`) ou lembrada de uma carga anterior. */
data class TaughtImportColumn(val letter: String, val title: String, val key: String, val target: String, val explicit: Boolean,
    val taughtAt: Instant? = null, val taughtByName: String? = null)
/** Pergunta que nenhuma coluna do arquivo alimentou; `expected` = o arquivo padrão costuma trazer essa pergunta. */
data class PendingImportQuestion(val key: String, val label: String, val number: String?, val column: String?, val expected: Boolean)
data class ImportColumnsReading(val canTeach: Boolean, val unknown: List<UnknownImportColumn> = emptyList(),
    val taught: List<TaughtImportColumn> = emptyList(), val pending: List<PendingImportQuestion> = emptyList()) {
    companion object { val NONE = ImportColumnsReading(false) }
}

/** Escolhas por chave de título: `explicit` (vieram nesta requisição) valem mais que `remembered` (gravadas antes). */
data class ImportColumnChoices(val explicit: Map<String, String> = emptyMap(), val remembered: Map<String, String> = emptyMap()) {
    companion object {
        /** Parâmetro `columns` (título ou chave → alvo): normaliza a chave e o "ignore". */
        fun normalize(raw: Map<String, String>): Map<String, String> = raw.entries.associate { (k, v) ->
            ImportColumnKey.of(k) to v.trim().let { if (it.equals(IGNORE_COLUMN, ignoreCase = true)) IGNORE_COLUMN else it }
        }.filterKeys { it.isNotEmpty() }
    }
}

/**
 * Amostra de uma coluna desconhecida. Só devolve valores que são respostas conhecidas (SIM, NÃO, NÃO SE APLICA,
 * NÃO PREENCHIDO e os que o leitor acrescenta em `extra`); qualquer outro conteúdo só liga `otherValues`.
 */
class ImportColumnSample(private val extra: (String) -> String? = { null }) {
    private val examples = linkedSetOf<String>(); private var other = false; private var filled = 0
    fun add(raw: String) {
        if (raw.isBlank()) return
        filled++
        val known = known(raw) ?: extra(ImportColumnKey.of(raw))
        if (known == null) other = true else if (examples.size < 3) examples += known
    }
    fun result(letter: String, title: String, key: String) = UnknownImportColumn(letter, title, key, examples.toList(), other, filled)

    private fun known(raw: String): String? = when (val t = ImportColumnKey.of(raw)) {
        "SIM" -> "SIM"
        "NAO" -> "NÃO"
        "NAO SE APLICA", "NAO SE APLCIA", "NA", "N A" -> "NÃO SE APLICA"
        else -> if (t.startsWith("NAO PREENCHID") || t.startsWith("NAO INFORM")) "NÃO PREENCHIDO" else null
    }
}

/**
 * Junta o reconhecimento de sempre com as colunas ensinadas. Ordem: apelidos (os desta requisição antes dos lembrados) e depois
 * o reconhecimento atual; uma pergunta não recebe duas colunas.
 * - Conflito que envolve escolha desta requisição: recusa (400), a pessoa corrige antes de gravar.
 * - Conflito só com apelido lembrado: vale o apelido; a outra coluna fica de fora com aviso (e aparece como desconhecida).
 * Colunas repetidas entre os reconhecidos de sempre (a pergunta 15 duas vezes no Forms) continuam como eram.
 */
object TaughtColumns {
    data class Header(val index: Int, val title: String, val key: String)
    data class Resolution(val targets: Map<Int, String>, val ignored: Set<Int>, val taught: List<TaughtImportColumn>, val warnings: List<String>)

    /**
     * @param teachable colunas com título que podem receber apelido
     * @param recognized alvo de cada coluna pelo reconhecimento de sempre (pode incluir colunas não ensináveis)
     * @param canonical alvo aceito (já na forma canônica) ou nulo se não existe
     * @param label texto da pergunta para as mensagens
     */
    fun resolve(teachable: List<Header>, recognized: Map<Int, String>, choices: ImportColumnChoices,
        canonical: (String) -> String?, label: (String) -> String): Resolution {
        val warnings = mutableListOf<String>()
        fun target(raw: String) = if (raw == IGNORE_COLUMN) IGNORE_COLUMN else canonical(raw)
        choices.explicit.forEach { (_, t) -> if (target(t) == null) throw ValidationException("columns", "Pergunta desconhecida na escolha de colunas: $t") }
        fun name(h: Header) = "${columnLetter(h.index)} (\"${h.title}\")"

        data class Alias(val header: Header, val target: String, val explicit: Boolean)
        val aliases = mutableListOf<Alias>()
        val usedKeys = mutableMapOf<String, Header>()
        for (h in teachable) {
            val explicit = choices.explicit[h.key]
            val raw = explicit ?: choices.remembered[h.key] ?: continue
            val first = usedKeys[h.key]
            if (first != null) {
                if (explicit != null) throw ValidationException("columns", "O título de ${name(h)} aparece também na coluna ${columnLetter(first.index)}; não dá para ensinar as duas")
                warnings += "Coluna ${name(h)} repete o título de uma coluna ensinada e fica de fora da carga."; continue
            }
            usedKeys[h.key] = h
            val t = target(raw)
            if (t == null) { warnings += "Coluna ${name(h)} foi ensinada para uma pergunta que não existe mais e fica de fora da carga."; continue }
            aliases += Alias(h, t, explicit != null)
        }
        // Dois apelidos para a mesma pergunta: o desta requisição vence o lembrado; dois desta requisição é erro.
        val kept = mutableListOf<Alias>(); val dropped = mutableSetOf<Int>()
        aliases.filter { it.target != IGNORE_COLUMN }.groupBy { it.target }.forEach { (t, group) ->
            val explicit = group.filter { it.explicit }
            if (explicit.size > 1) throw ValidationException("columns", "A pergunta \"${label(t)}\" recebeu duas colunas: ${explicit.joinToString(" e ") { columnLetter(it.header.index) }}")
            val winner = explicit.firstOrNull() ?: group.first()
            kept += winner
            (group - winner).forEach { dropped += it.header.index; warnings += "Coluna ${name(it.header)}: a pergunta \"${label(t)}\" já recebe a coluna ${columnLetter(winner.header.index)}. Esta fica de fora da carga." }
        }
        val ignored = aliases.filter { it.target == IGNORE_COLUMN }.map { it.header.index }.toSet()
        val claimed = kept.associateBy { it.target }
        val targets = kept.associate { it.header.index to it.target }.toMutableMap()
        val aliased = aliases.map { it.header.index }.toSet()
        for ((i, t) in recognized.toSortedMap()) {
            if (i in aliased) continue
            val owner = claimed[t]
            if (owner != null) {
                val title = teachable.firstOrNull { it.index == i }?.title.orEmpty()
                if (owner.explicit) throw ValidationException("columns", "A pergunta \"${label(t)}\" já é reconhecida na coluna ${columnLetter(i)} (\"$title\"); escolha outra pergunta para a coluna ${columnLetter(owner.header.index)}")
                warnings += "Coluna ${columnLetter(i)} (\"$title\"): a pergunta \"${label(t)}\" já recebe a coluna ${columnLetter(owner.header.index)}, ensinada antes. Esta fica de fora da carga."
                continue
            }
            targets[i] = t
        }
        val taught = (kept + aliases.filter { it.target == IGNORE_COLUMN }).sortedBy { it.header.index }
            .map { TaughtImportColumn(columnLetter(it.header.index), it.header.title, it.header.key, it.target, it.explicit) }
        return Resolution(targets - dropped, ignored, taught, warnings)
    }
}
