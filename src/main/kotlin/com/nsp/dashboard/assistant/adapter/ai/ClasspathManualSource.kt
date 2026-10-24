package com.nsp.dashboard.assistant.adapter.ai

import com.nsp.dashboard.assistant.domain.ManualChunk
import com.nsp.dashboard.assistant.domain.ManualParser
import com.nsp.dashboard.assistant.usecase.port.ManualSourcePort
import org.springframework.core.io.support.PathMatchingResourcePatternResolver

/** O manual do sistema vem dentro do jar, na pasta assistant/manual (um .md por área). */
class ClasspathManualSource(private val pattern: String = "classpath*:assistant/manual/*.md") : ManualSourcePort {
    override fun load(): List<ManualChunk> = PathMatchingResourcePatternResolver().getResources(pattern)
        .sortedBy { it.filename }
        .flatMap { resource -> ManualParser.parse(resource.filename!!, resource.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }) }
}
