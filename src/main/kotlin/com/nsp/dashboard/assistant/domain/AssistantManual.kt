package com.nsp.dashboard.assistant.domain

import java.text.Normalizer
import kotlin.math.ln
import kotlin.math.sqrt

/** Um trecho do manual do sistema: uma seção "## " de um arquivo, recuperada sozinha pelo assistente. */
data class ManualChunk(val id: String, val file: String, val area: String, val title: String, val route: String?, val text: String) {
    val content get() = "$area — $title\n$text"
}

/**
 * Lê o manual em Markdown: "# Área", "Tela: /rota" (da área ou da seção, logo abaixo do título) e uma seção por "## ".
 * O texto antes da primeira seção vira um trecho com o nome da área.
 */
object ManualParser {
    fun parse(file: String, markdown: String): List<ManualChunk> {
        val chunks = mutableListOf<ManualChunk>()
        var area = file.substringBeforeLast('.')
        var areaRoute: String? = null
        var title: String? = null
        var route: String? = null
        var section = false
        val body = mutableListOf<String>()
        fun flush() {
            val text = body.joinToString("\n").trim()
            if (title != null && text.isNotEmpty()) chunks += ManualChunk("$file#${chunks.size + 1}", file, area, title!!, route ?: areaRoute, text)
            body.clear()
        }
        for (line in markdown.lines()) when {
            line.startsWith("# ") -> { flush(); area = line.removePrefix("# ").trim(); title = area; route = null; areaRoute = null; section = false }
            line.startsWith("## ") -> { flush(); title = line.removePrefix("## ").trim(); route = null; section = true }
            line.startsWith("Tela:") && body.all { it.isBlank() } -> line.removePrefix("Tela:").trim().ifEmpty { null }.let {
                if (section) route = it else areaRoute = it
            }
            else -> body += line
        }
        flush()
        return chunks
    }
}

/** Palavras de busca: sem acento, minúsculas, sem plural e cortadas em 6 letras ("notificações" e "notificar" viram "notifi"). */
object SearchTerms {
    private val stopWords = setOf(
        "a", "o", "as", "os", "de", "da", "do", "das", "dos", "e", "em", "no", "na", "nos", "nas", "um", "uma", "uns", "umas",
        "para", "pra", "pro", "por", "com", "que", "como", "eu", "se", "ao", "aos", "ou", "meu", "minha", "onde", "qual", "quais",
        "quando", "isso", "esse", "essa", "este", "esta", "ja", "ta", "to", "tem", "ter", "ser", "sao", "foi", "faz", "fazer", "mais",
        "muito", "sobre", "pelo", "pela", "voce", "vc", "ele", "ela", "me", "mim", "lhe", "sistema", "nsp", "aqui", "ai", "la", "nao",
        "sim", "consigo", "posso", "pode", "quero", "preciso", "tela", "fica", "ficar", "existe", "ha", "seu", "sua", "isto",
    )
    fun of(text: String): List<String> = Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("[\\u0300-\\u036f]"), "")
        .lowercase().split(Regex("[^a-z0-9]+")).filter { it.length >= 2 && it !in stopWords }.map(::stem)
    private fun stem(word: String): String {
        val singular = when {
            word.length > 4 && word.endsWith("oes") -> word.dropLast(3) + "ao"
            word.length > 3 && word.endsWith("s") -> word.dropLast(1)
            else -> word
        }
        return singular.take(6)
    }
}

/** BM25 sobre os trechos; o título conta duas vezes porque costuma ser a pergunta que o trecho responde. */
class LexicalIndex(documents: List<Pair<String, String>>, private val k1: Double = 1.2, private val b: Double = 0.75) {
    private val terms = documents.map { (id, text) -> id to SearchTerms.of(text).groupingBy { it }.eachCount() }
    private val lengths = terms.associate { (id, counts) -> id to counts.values.sum() }
    private val averageLength = lengths.values.average().takeIf { !it.isNaN() && it > 0 } ?: 1.0
    private val documentFrequency = terms.flatMap { it.second.keys }.groupingBy { it }.eachCount()

    fun search(query: String, limit: Int): List<Pair<String, Double>> {
        val queryTerms = SearchTerms.of(query).distinct()
        if (queryTerms.isEmpty()) return emptyList()
        val total = terms.size.toDouble()
        return terms.map { (id, counts) ->
            id to queryTerms.sumOf { term ->
                val frequency = counts[term] ?: return@sumOf 0.0
                val df = documentFrequency.getValue(term)
                val idf = ln(1 + (total - df + 0.5) / (df + 0.5))
                idf * frequency * (k1 + 1) / (frequency + k1 * (1 - b + b * lengths.getValue(id) / averageLength))
            }
        }.filter { it.second > 0 }.sortedByDescending { it.second }.take(limit)
    }
}

object VectorMath {
    fun cosine(a: FloatArray, b: FloatArray): Double {
        if (a.size != b.size) return 0.0
        var dot = 0.0; var na = 0.0; var nb = 0.0
        for (i in a.indices) { dot += a[i] * b[i]; na += a[i] * a[i]; nb += b[i] * b[i] }
        return if (na == 0.0 || nb == 0.0) 0.0 else dot / (sqrt(na) * sqrt(nb))
    }
}

/** Junta rankings diferentes (palavras e significado) pela posição de cada trecho, sem precisar comparar as notas. */
object RankFusion {
    fun reciprocal(rankings: List<List<String>>, k: Int = 60, weights: List<Double> = rankings.map { 1.0 }): List<String> {
        val scores = mutableMapOf<String, Double>()
        rankings.forEachIndexed { index, ranking -> ranking.forEachIndexed { position, id -> scores[id] = (scores[id] ?: 0.0) + weights[index] / (k + position + 1) } }
        return scores.entries.sortedByDescending { it.value }.map { it.key }
    }
}
