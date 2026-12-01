package com.nsp.dashboard.assistant.usecase.query

import com.nsp.dashboard.assistant.domain.*
import com.nsp.dashboard.assistant.usecase.port.*
import org.slf4j.LoggerFactory
import java.security.MessageDigest
import java.time.Clock
import java.time.Duration
import java.time.Instant

/**
 * Busca híbrida no manual: palavras (BM25) e significado (vetores), juntas por posição.
 * Sem vetores (provedor fora do ar), a busca por palavras continua respondendo sozinha.
 */
class SearchManualQuery(
    source: ManualSourcePort, private val embeddings: EmbeddingPort, private val cache: EmbeddingCachePort, private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(javaClass)
    val chunks: List<ManualChunk> = source.load()
    private val byId = chunks.associateBy { it.id }
    private val lexical = LexicalIndex(chunks.map { it.id to "${it.area} ${it.title} ${it.title} ${it.text}" })
    /** Área e título da seção, sem o texto: é o que diz a que tela a seção pertence. */
    private val areaLexical = LexicalIndex(chunks.map { it.id to "${it.area} ${it.title}" })
    @Volatile private var vectors: Map<String, FloatArray> = emptyMap()
    @Volatile private var lastAttempt: Instant? = null

    /** Todos os trechos já têm vetor (ou não há provedor de vetores). */
    val ready get() = embeddings.model == null || vectors.size == chunks.size

    /** Prepara os vetores do manual; os que já estão guardados no banco não são pedidos de novo. */
    @Synchronized fun warmUp() {
        val model = embeddings.model ?: return
        if (vectors.size == chunks.size) return
        lastAttempt = clock.instant()
        val hashes = chunks.associate { it.id to hash("$model\n${it.content}") }
        val stored = cache.find(hashes.values)
        val missing = chunks.filter { hashes.getValue(it.id) !in stored }
        val fresh = mutableMapOf<String, FloatArray>()
        for (batch in missing.chunked(50)) {
            val result = embeddings.documents(batch.map { it.content }) ?: break
            batch.zip(result).forEach { (chunk, vector) -> fresh[hashes.getValue(chunk.id)] = vector }
        }
        if (fresh.isNotEmpty()) cache.save(fresh)
        val all = stored + fresh
        vectors = chunks.mapNotNull { chunk -> all[hashes.getValue(chunk.id)]?.let { chunk.id to it } }.toMap()
        log.info("Manual do assistente: {} trechos, {} com vetor", chunks.size, vectors.size)
    }

    /**
     * `screen` é o nome da tela aberta (título da rota, ex.: "Lançamentos da Cirurgia Segura"): os trechos da área dessa tela
     * ganham um peso a mais, para "como envio isto?" responder sobre a tela em que a pessoa está.
     */
    fun execute(question: String, limit: Int = 5, screen: String? = null): List<ManualChunk> {
        val words = lexical.search(question, 20).map { it.first }
        if (vectors.size < chunks.size && embeddings.model != null && lastAttempt.let { it == null || it.isBefore(clock.instant().minus(Duration.ofMinutes(10))) })
            runCatching { warmUp() }.onFailure { log.warn("Vetores do manual indisponíveis: {}", it.javaClass.simpleName) }
        val meaning = if (vectors.isEmpty()) emptyList() else embeddings.query(question)?.let { query ->
            vectors.entries.map { it.key to VectorMath.cosine(query, it.value) }.sortedByDescending { it.second }.take(20).map { it.first }
        }.orEmpty()
        val onScreen = screen?.takeIf { it.isNotBlank() }?.let { name -> areaLexical.search(name, 10).map { it.first } }.orEmpty()
        return RankFusion.reciprocal(listOf(words, meaning).filter { it.isNotEmpty() }, weights = listOf(1.0, 1.0)).let { fused ->
            if (onScreen.isEmpty()) fused else RankFusion.reciprocal(listOf(fused, onScreen), weights = listOf(1.0, SCREEN_WEIGHT))
        }.take(limit).mapNotNull(byId::get)
    }

    private fun hash(text: String) = MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

    private companion object { const val SCREEN_WEIGHT = 0.35 }
}
