package com.nsp.dashboard.assistant.adapter.ai

import com.nsp.dashboard.assistant.usecase.port.EmbeddingPort
import dev.langchain4j.data.segment.TextSegment
import dev.langchain4j.model.embedding.EmbeddingModel
import org.slf4j.LoggerFactory

/** Vetores do Gemini: um modelo para os trechos do manual e outro (mesma família) para as perguntas. */
class GeminiManualEmbeddings(override val model: String?, private val documents: EmbeddingModel?, private val queries: EmbeddingModel?) : EmbeddingPort {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun documents(texts: List<String>): List<FloatArray>? = attempt("documents") {
        documents?.embedAll(texts.map(TextSegment::from))?.content()?.map { it.vector() }?.takeIf { it.size == texts.size }
    }

    override fun query(text: String): FloatArray? = attempt("query") { queries?.embed(text)?.content()?.vector() }

    private fun <T> attempt(kind: String, call: () -> T?): T? = try { call() } catch (ex: Exception) {
        log.warn("Vetores do assistente indisponíveis: kind={}, type={}", kind, ex.javaClass.simpleName)
        null
    }
}
