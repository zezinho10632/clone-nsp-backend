package com.nsp.dashboard.xray

import com.nsp.dashboard.xray.domain.*
import com.nsp.dashboard.xray.adapter.ai.XrayReadingJsonAdapter
import com.nsp.dashboard.xray.usecase.command.XrayReadingPrompt
import java.time.Instant
import java.util.UUID
import org.junit.jupiter.api.Test
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.KotlinModule
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.*

class XrayParityTest {
    private val mapper = JsonMapper.builder().addModule(KotlinModule.Builder().build()).build()
    private fun tree(value: Any): JsonNode = mapper.valueToTree(value)
    // JS omite mark quando não existe. Domain usa null; equivale ao campo opcional no JSON.
    private fun normalize(node: JsonNode): Any? = when {
        node.isNull -> null
        node.isNumber -> node.asDouble()
        node.isString -> node.asString()
        node.isBoolean -> node.asBoolean()
        node.isArray -> node.toList().map(::normalize)
        else -> node.properties().filterNot { it.key == "mark" && it.value.isNull }.associate { it.key to normalize(it.value) }
    }
    @Test fun `porte preserva achados metricas panorama prioridades e leitura do motor original`() {
        Files.list(Path.of("src/test/resources/xray")).use { paths -> paths.filter { it.toString().endsWith(".json") }.sorted().forEach { file ->
            val fixture = mapper.readTree(file.toFile())
            val data = mapper.treeToValue(fixture["data"], XrayData::class.java)
            val scope = mapper.treeToValue(fixture["scope"], XrayScope::class.java)
            val actual = XrayAnalyzer.analyze(data, scope); val expected = fixture["expected"]
            for ((name, value) in listOf("scope" to actual.scope, "months" to actual.months, "notLoaded" to actual.notLoaded, "units" to actual.units,
                "findings" to actual.findings, "metrics" to actual.metrics, "panorama" to actual.panorama, "priorities" to actual.priorities))
                {
                    if (name == "findings") {
                        val byFp = tree(value).toList().associateBy { it["fp"].asString() }
                        assertEquals(expected[name].size(), byFp.size, "$file: quantidade de achados")
                        for (f in expected[name]) assertEquals(normalize(f), normalize(byFp.getValue(f["fp"].asString())), "$file: ${f["fp"].asString()}")
                    }
                    assertEquals(normalize(expected[name]), normalize(tree(value)), "$file: $name")
                }
            val label = scope.label(data.sectors.find { it.id == scope.sector }?.name, actual.months)
            assertEquals(expected["scopeLabel"].asString(), label)
            val reading = XrayRuleReading.read(actual, label)
            assertEquals(normalize(expected["reading"]), normalize(tree(reading)), "$file: ruleReading")
            val id=UUID.randomUUID(); val ts=Instant.parse("2030-07-01T00:00:00Z")
            val run=XrayRun(id,ts,"ficticio@exemplo.test","Autor Fictício",scope.key(),label,actual,reading,"regras",ts,"Sistema (Raio-X)",durationMs=0)
            val full=XrayFullRun(run,actual.findings.map { XrayTrackedFinding(XrayOccurrence(UUID.randomUUID(),id,it),null,true,false) },emptyList(),null,emptyList())
            val prompt=XrayReadingPrompt(XrayReadingJsonAdapter(mapper)).create(full)
            val originalPrompt=expected["prompt"].asString()
            val delimiter="DADOS DO RAIO-X:\n"
            assertEquals(originalPrompt.substringBefore(delimiter),prompt.substringBefore(delimiter),"$file: instruções IA")
            val originalData=mapper.readTree(originalPrompt.substringAfter(delimiter).replace(Regex(""""sector_id":(\d+)"""), "\"sector_id\":\"$1\""))
            assertEquals(normalize(originalData),normalize(mapper.readTree(prompt.substringAfter(delimiter))),"$file: dados IA")
        } }
    }
}
