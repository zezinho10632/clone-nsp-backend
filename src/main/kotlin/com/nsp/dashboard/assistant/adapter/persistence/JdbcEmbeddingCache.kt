package com.nsp.dashboard.assistant.adapter.persistence

import com.nsp.dashboard.assistant.usecase.port.EmbeddingCachePort
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import java.nio.ByteBuffer

class JdbcEmbeddingCache(private val jdbc: NamedParameterJdbcTemplate) : EmbeddingCachePort {
    override fun find(hashes: Collection<String>): Map<String, FloatArray> {
        if (hashes.isEmpty()) return emptyMap()
        return jdbc.query("SELECT content_hash, vector FROM assistant_embeddings WHERE content_hash IN (:hashes)", mapOf("hashes" to hashes)) { rs, _ ->
            rs.getString("content_hash") to ByteBuffer.wrap(rs.getBytes("vector")).asFloatBuffer().let { buffer -> FloatArray(buffer.remaining()).also(buffer::get) }
        }.toMap()
    }

    override fun save(vectors: Map<String, FloatArray>) {
        jdbc.batchUpdate("INSERT INTO assistant_embeddings (content_hash, vector) VALUES (:hash, :vector) ON CONFLICT (content_hash) DO NOTHING",
            vectors.map { (hash, vector) ->
                mapOf("hash" to hash, "vector" to ByteBuffer.allocate(vector.size * 4).apply { asFloatBuffer().put(vector) }.array())
            }.toTypedArray())
    }
}
