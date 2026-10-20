package com.nsp.dashboard.reporting.domain.analysis

import java.math.BigDecimal
import java.math.RoundingMode

/** Recebe somente folhas numéricas: o domínio não conhece o formato JSON dos fatos. */
class NarrativeNumberPolicy {
    private val numbers = Regex("""\d+(?:[.,]\d+)?""")
    private fun rounded(value: BigDecimal) = value.setScale(1, RoundingMode.HALF_UP)

    fun forbiddenNumbers(texts: List<String>, facts: Collection<BigDecimal>): Set<String> {
        val allowed = ((0..12).map { it.toBigDecimal() } + facts.flatMap { value ->
            val absolute = value.abs()
            listOf(value, absolute, absolute.setScale(0, RoundingMode.HALF_UP), rounded(absolute)).flatMap { listOf(it, -it) }
        }).map(::rounded).toSet()
        return texts.flatMap { numbers.findAll(it).map { match -> match.value }.toList() }.filter { token ->
            val thousands = token.matches(Regex("""\d{1,3}\.\d{3}""")) &&
                facts.any { it.abs().compareTo(token.replace(".", "").toBigDecimal()) == 0 }
            val value = if (thousands) token.replace(".", "").toBigDecimal() else token.replace(',', '.').toBigDecimal()
            rounded(value) !in allowed
        }.toSet()
    }
}
