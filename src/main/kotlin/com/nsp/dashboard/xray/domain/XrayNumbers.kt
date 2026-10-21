package com.nsp.dashboard.xray.domain

import java.text.Collator
import java.text.Normalizer
import java.text.NumberFormat
import java.math.RoundingMode
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor

object XrayNumbers {
    val months = listOf("Jan", "Fev", "Mar", "Abr", "Mai", "Jun", "Jul", "Ago", "Set", "Out", "Nov", "Dez")
    val longMonths = listOf("janeiro", "fevereiro", "março", "abril", "maio", "junho", "julho", "agosto", "setembro", "outubro", "novembro", "dezembro")
    val indicators = listOf(Triple("pulseira", "Pulseira completa", 80), Triple("comunicacao", "Comunicação com o paciente", 80),
        Triple("medicacao", "Medicação identificada corretamente", 80), Triple("higiene", "Adesão à higiene das mãos", 80),
        Triple("queda_adm", "Risco de queda na admissão", 95), Triple("queda_dia", "Risco de queda diária", 80),
        Triple("lp_adm", "Risco de LP na admissão", 95), Triple("lp_dia", "Risco de LP diária", 80))
    val severities = linkedMapOf("critica" to 4, "alta" to 3, "media" to 2, "baixa" to 1, "positivo" to 0)
    val severityLabels = listOf("Crítico", "Alto", "Médio", "Baixo", "Destaque").let { severities.keys.zip(it).toMap() }
    val dimensions = linkedMapOf("consistencia" to "Consistência", "desempenho" to "Desempenho", "problemas" to "Problemas")
    val statuses = linkedMapOf("aberto" to "Aberto", "em_analise" to "Em análise", "resolvido" to "Resolvido", "justificado" to "Justificado")
    val bases = linkedMapOf("classification" to "Classificação", "description" to "Descrição", "category" to "Categoria profissional")
    fun r1(v: Double?) = v?.let { val rounded = floor(it * 10 + 0.5) / 10; if (rounded == 0.0 && it.toRawBits() < 0) -0.0 else rounded }
    fun number(v: Double?, digits: Int = 3): String = NumberFormat.getNumberInstance(Locale.forLanguageTag("pt-BR")).apply { maximumFractionDigits = digits; roundingMode = RoundingMode.HALF_UP }.format(v ?: 0.0)
    fun pct(v: Double?) = if (v == null) "—" else number(r1(v), 1) + "%"
    fun pts(v: Double) = number(abs(r1(v)!!), 1) + " pts"
    fun mean(v: List<Double?>): Double? = v.filterNotNull().takeIf { it.isNotEmpty() }?.average()
    fun norm(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("[\\u0300-\\u036f]"), "").uppercase(Locale.ROOT).replace(Regex("[^A-Z0-9]+"), "")
    fun mes(m: Int, y: Int) = "${months[m - 1]}/$y"
    fun ym(y: Int, m: Int) = "$y-${m.toString().padStart(2, '0')}"
    fun lc(s: String) = s.replaceFirstChar { it.lowercase() }
    fun compare(a: String, b: String) = Collator.getInstance(Locale.ENGLISH).compare(a, b)
}
