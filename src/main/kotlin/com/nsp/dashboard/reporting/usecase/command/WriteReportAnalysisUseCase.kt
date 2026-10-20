package com.nsp.dashboard.reporting.usecase.command

import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.reporting.domain.analysis.*
import com.nsp.dashboard.reporting.usecase.port.*
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper
import java.math.BigDecimal
import java.security.MessageDigest
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.UUID

data class WriteReportAnalysisInput(val sectorName: String, val periodLabel: String, val comparisonYear: Int, val facts: JsonNode)
enum class ReportAnalysisStatus { WRITTEN, UNAVAILABLE }
data class ReportAnalysisResult(
    val status: ReportAnalysisStatus, val reason: AnalysisUnavailableReason? = null,
    val provider: String? = null, val model: String? = null, val cached: Boolean = false,
    val narrative: ReportNarrative? = null,
) {
    companion object {
        fun unavailable(reason: AnalysisUnavailableReason) = ReportAnalysisResult(ReportAnalysisStatus.UNAVAILABLE, reason)
    }
}

class WriteReportAnalysisUseCase(
    private val narrator: ReportNarratorPort,
    private val knowledge: ReportKnowledgePort,
    private val current: CurrentUserProvider,
    private val mapper: ObjectMapper,
    private val clock: Clock,
    private val maxRequestsPerHour: Int = 12,
) {
    private data class Cached(val result: ReportAnalysisResult, val expiresAt: Instant)
    private val cache = LinkedHashMap<String, Cached>()
    private val requests = mutableMapOf<UUID, ArrayDeque<Instant>>()
    private val lock = Any()
    private val policy = NarrativeNumberPolicy()
    private val prompt = ReportAnalysisPrompt()

    fun execute(input: WriteReportAnalysisInput): ReportAnalysisResult {
        val userId = current.require().id
        val key = cacheKey(input)
        synchronized(lock) {
            val now = clock.instant()
            cache.entries.removeIf { !it.value.expiresAt.isAfter(now) }
            cache[key]?.let { return it.result.copy(cached = true) }
            requests.entries.removeIf { (_, times) ->
                while (times.firstOrNull()?.let { !it.isAfter(now.minus(Duration.ofHours(1))) } == true) times.removeFirst()
                times.isEmpty()
            }
            val times = requests.getOrPut(userId) { ArrayDeque() }
            if (times.size >= maxRequestsPerHour) return ReportAnalysisResult.unavailable(AnalysisUnavailableReason.USER_LIMIT)
            times.addLast(now)
        }
        val indicators = input.facts.path("indicators").takeIf { it.isArray }?.mapNotNull {
            it.path("key").takeIf { keyNode -> keyNode.isString }?.asString()
        }?.toSet().orEmpty()
        var request = prompt.create(input, knowledge.excerptsFor(indicators))
        // O ano de comparação vai no pedido fora de facts e pode ser citado no texto ("sobre 2025").
        val numbers = numericLeaves(input.facts) + input.comparisonYear.toBigDecimal()
        repeat(2) { attempt ->
            when (val outcome = narrator.narrate(request)) {
                NarrationOutcome.Disabled -> return ReportAnalysisResult.unavailable(AnalysisUnavailableReason.DISABLED)
                NarrationOutcome.RateLimited -> return ReportAnalysisResult.unavailable(AnalysisUnavailableReason.RATE_LIMITED)
                is NarrationOutcome.Failed -> return ReportAnalysisResult.unavailable(AnalysisUnavailableReason.FAILED)
                is NarrationOutcome.Written -> {
                    val narrative = try { parse(outcome.json) } catch (_: Exception) {
                        return ReportAnalysisResult.unavailable(AnalysisUnavailableReason.FAILED)
                    }
                    val forbidden = policy.forbiddenNumbers(narrative.texts(), numbers)
                    if (forbidden.isEmpty()) {
                        val result = ReportAnalysisResult(ReportAnalysisStatus.WRITTEN, provider = outcome.provider,
                            model = outcome.model, narrative = narrative)
                        synchronized(lock) {
                            if (cache.size >= 200) cache.remove(cache.keys.first())
                            cache[key] = Cached(result, clock.instant().plus(Duration.ofHours(24)))
                        }
                        return result
                    }
                    if (attempt == 1) return ReportAnalysisResult.unavailable(AnalysisUnavailableReason.REJECTED)
                    request = request.copy(userPrompt = request.userPrompt +
                        "\nReescreva a análise inteira. Estes números não existem nos dados e devem ser removidos: ${forbidden.joinToString()}. Use somente facts.")
                }
            }
        }
        return ReportAnalysisResult.unavailable(AnalysisUnavailableReason.REJECTED)
    }

    private fun parse(json: String): ReportNarrative {
        val clean = json.trim().let { text ->
            Regex("""^```(?:json)?\s*([\s\S]*?)\s*```$""", RegexOption.IGNORE_CASE).matchEntire(text)?.groupValues?.get(1) ?: text
        }
        // readTree alone can accept trailing JSON; enforce a single root value.
        val node = mapper.reader().with(tools.jackson.databind.DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readTree(clean)
        require(node.isObject)
        fun text(name: String): String = node.path(name).also { require(it.isString) }.asString()
        fun list(name: String): List<String> = node.path(name).also { require(it.isArray) }.toList().map {
            require(it.isString); it.asString()
        }
        return ReportNarrative(text("summary"), list("attention"), list("highlights"), list("recommendations"))
    }

    private fun numericLeaves(node: JsonNode): List<BigDecimal> = when {
        node.isNumber -> listOf(node.asString().toBigDecimal())
        node.isObject -> node.properties().flatMap { numericLeaves(it.value) }
        node.isArray -> node.flatMap(::numericLeaves)
        else -> emptyList()
    }
    private fun canonical(node: JsonNode): String = when {
        node.isObject -> node.properties().sortedBy { it.key }.joinToString(",", "{", "}") {
            mapper.writeValueAsString(it.key) + ":" + canonical(it.value)
        }
        node.isArray -> node.joinToString(",", "[", "]", transform = ::canonical)
        node.isNumber -> node.asString().toBigDecimal().stripTrailingZeros().toPlainString()
        else -> node.toString()
    }
    private fun cacheKey(input: WriteReportAnalysisInput): String {
        val context = mapper.writeValueAsString(listOf(input.sectorName, input.periodLabel, input.comparisonYear))
        return MessageDigest.getInstance("SHA-256").digest((context + canonical(input.facts)).toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }
}
