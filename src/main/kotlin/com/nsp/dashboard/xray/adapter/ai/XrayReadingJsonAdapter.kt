package com.nsp.dashboard.xray.adapter.ai

import com.nsp.dashboard.xray.domain.*
import com.nsp.dashboard.xray.usecase.port.XrayReadingCodecPort
import org.springframework.stereotype.Component
import tools.jackson.databind.DeserializationFeature
import tools.jackson.databind.ObjectMapper

@Component
class XrayReadingJsonAdapter(private val mapper: ObjectMapper) : XrayReadingCodecPort {
    override fun stringify(value: Any?): String = mapper.writeValueAsString(value)
    /** validReading do motor: strings nos campos nomeados e arrays; aceita cercas ```json. */
    override fun parse(json: String): XrayReading? = try {
        val text = json.trim().let { Regex("""^```(?:json)?\s*([\s\S]*?)\s*```$""", RegexOption.IGNORE_CASE).matchEntire(it)?.groupValues?.get(1) ?: it }
        val node = mapper.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readTree(text)
        if (!node.isObject || !node.path("resumo").isString || !node.path("leituras").isArray || !node.path("prioridades").isArray) null
        else if (!node.path("leituras").all { it.isObject && it.path("tema").isString && it.path("mostra").isString && it.path("hipoteses").isArray && it.path("faltam").isArray }) null
        else XrayReading(node["resumo"].asString(), node["leituras"].toList().map { l ->
            XrayReadingSection(l["tema"].asString(), l["mostra"].asString(), l["hipoteses"].toList().map { mapper.treeToValue(it, Any::class.java) }, l["faltam"].toList().map { mapper.treeToValue(it, Any::class.java) })
        }, node["prioridades"].toList().map { mapper.treeToValue(it, Any::class.java) })
    } catch (_: Exception) { null }
}
