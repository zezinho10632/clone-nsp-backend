package com.nsp.dashboard.assistant

import com.nsp.dashboard.assistant.adapter.ai.ClasspathManualSource
import com.nsp.dashboard.assistant.domain.ManualParser
import com.nsp.dashboard.assistant.usecase.port.EmbeddingCachePort
import com.nsp.dashboard.assistant.usecase.port.EmbeddingPort
import com.nsp.dashboard.assistant.usecase.query.SearchManualQuery
import org.junit.jupiter.api.Test
import java.time.Clock
import kotlin.test.assertTrue

/**
 * Avaliação da busca do manual sem IA (só palavras): para cada pergunta de `assistant/eval/perguntas.tsv`,
 * a seção esperada precisa vir entre os 5 trechos entregues ao modelo. Com os vetores do Gemini a busca só melhora.
 */
class ManualRetrievalEvalTest {
    private val noVectors = object : EmbeddingPort {
        override val model: String? = null
        override fun documents(texts: List<String>) = null
        override fun query(text: String) = null
    }
    private val noCache = object : EmbeddingCachePort { override fun find(hashes: Collection<String>) = emptyMap<String, FloatArray>(); override fun save(vectors: Map<String, FloatArray>) {} }

    @Test fun `manual tem formato valido e cada pergunta do conjunto acha a secao certa`() {
        val source = ClasspathManualSource()
        val chunks = source.load()
        assertTrue(chunks.size >= 40, "manual com poucas seções: ${chunks.size}")
        chunks.forEach { chunk ->
            assertTrue(chunk.route == null || chunk.route.startsWith("/"), "Tela inválida em ${chunk.file}: ${chunk.route}")
            assertTrue(chunk.text.length in 40..2500, "Seção fora do tamanho em ${chunk.file}: ${chunk.title} (${chunk.text.length})")
        }
        val search = SearchManualQuery(source, noVectors, noCache, Clock.systemUTC())
        val cases = javaClass.getResourceAsStream("/assistant/eval/perguntas.tsv")!!.bufferedReader().readLines().filter { it.isNotBlank() }.map { it.split('\t') }
        assertTrue(cases.size >= 30, "conjunto de avaliação pequeno: ${cases.size}")
        val misses = cases.filter { (question, file, title) ->
            assertTrue(chunks.any { it.file == file && it.title == title.trim() }, "Seção esperada não existe: $file / $title")
            search.execute(question).none { it.file == file && it.title == title.trim() }
        }
        val hitRate = 1.0 - misses.size.toDouble() / cases.size
        println("Busca no manual: ${cases.size - misses.size}/${cases.size} acertos entre os 5 primeiros")
        misses.forEach { println("  errou: ${it[0]} → ${it[1]} / ${it[2]}") }
        assertTrue(hitRate >= 0.85, "acerto da busca abaixo de 85%: ${"%.0f".format(hitRate * 100)}%")
    }

    @Test fun `o nome da tela aberta puxa a area dela na busca`() {
        val search = SearchManualQuery(ClasspathManualSource(), noVectors, noCache, Clock.systemUTC())
        val question = "como carrego a planilha aqui"
        assertTrue(search.execute(question, 3, "Lançamentos do Parto Seguro").first().file == "parto-seguro.md", "tela do Parto deveria puxar o manual do Parto")
        assertTrue(search.execute(question, 3, "Lançamentos da Cirurgia Segura").first().file == "cirurgia-segura.md", "tela da Cirurgia deveria puxar o manual da Cirurgia")
    }

    @Test fun `parser ignora texto antes do primeiro titulo de area`() {
        assertTrue(ManualParser.parse("x.md", "solto\n# Área\n## Seção\ntexto da seção").single().title == "Seção")
    }
}
