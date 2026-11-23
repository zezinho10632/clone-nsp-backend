package com.nsp.dashboard.birth.domain

import com.nsp.dashboard.shared.domain.ValidationException
import java.time.Instant
import java.util.Locale
import java.util.UUID

data class BirthChecklist(
    val id: String, val competence: String, val origin: String,
    val birthDate: String? = null, val collectionDate: String? = null, val submittedAt: String? = null,
    val initials: String? = null, val record: String? = null,
    val answers: Map<String, String> = emptyMap(), val details: Map<String, String> = emptyMap(),
    val multi: Map<String, List<String>> = emptyMap(), val bloodLossMl: Double? = null, val bloodLossIc: Double? = null,
    val responsible: String? = null, val row: Int? = null, val userId: UUID? = null, val userName: String? = null,
    val updatedBy: String? = null, val createdAt: Instant? = null, val updatedAt: Instant? = null,
    /** Veio da planilha e foi corrigido na tela depois (V36): a recarga não o substitui mais (nem zera `details`). */
    val screenEditedAt: Instant? = null,
) {
    val displayResponsible get() = responsible?.ifEmpty { null } ?: userName?.ifEmpty { null }
}
data class BirthInput(val birthDate: String? = null, val collectionDate: String? = null,
    val initials: String? = null, val record: String? = null, val answers: Map<String, String?> = emptyMap(),
    val details: Map<String, Any?> = emptyMap(), val multi: Map<String, List<String>> = emptyMap(),
    val bloodLossMl: Any? = null, val bloodLossIc: Any? = null)
data class BirthFill(val done: Int, val total: Int, val pct: Double?) {
    val state get() = if (done == 0) "pendente" else if (done == total) "completo" else "parcial"
}
data class BirthScore(val yes: Int, val base: Int, val pct: Double?) { val failures get() = base - yes }
object BirthRules {
    fun pct(a: Int, b: Int): Double? = if (b == 0) null else Math.round((a.toDouble() / b * 100) * 10) / 10.0
    fun filled(r: BirthChecklist, q: BirthQuestion) = if (q.type == "multi") !r.multi[q.key].isNullOrEmpty() else !r.answers[q.key].isNullOrEmpty()
    fun fillScore(r: BirthChecklist, moment: String? = null): BirthFill {
        val qs = BirthCatalog.questions.filter { moment == null || it.moment == moment }
        val done = qs.count { filled(r,it) }
        return BirthFill(done,qs.size,pct(done,qs.size))
    }
    fun confScore(r: BirthChecklist, moment: String? = null): BirthScore {
        val values = BirthCatalog.questions.filter { it.kind == "conf" && (moment == null || it.moment == moment) }.map { r.answers[it.key] }
        val yes = values.count { it == "SIM" }; val base = values.count { it == "SIM" || it == "NÃO" }
        return BirthScore(yes,base,pct(yes,base))
    }
    // JSON numbers stringify without a trailing .0 in JavaScript (important for qty details).
    private fun scalarText(value: Any): String {
        if (value !is Number) return value.toString()
        val n = value.toDouble()
        if (!n.isFinite()) return n.toString()
        if (n == 0.0) return "0"
        val decimal = java.math.BigDecimal.valueOf(n).stripTrailingZeros()
        return if (kotlin.math.abs(n) >= 0.000001 && kotlin.math.abs(n) < 1e21) decimal.toPlainString()
            else decimal.toString().lowercase(Locale.ROOT)
    }
    fun validate(input: BirthInput): BirthInput {
        fun fail(field: String, message: String): Nothing = throw ValidationException(field,message)
        val day = Regex("\\d{4}-\\d{2}-\\d{2}")
        if (!day.matches(input.birthDate.orEmpty())) fail("birthDate","Informe a data do parto")
        if (!input.collectionDate.isNullOrEmpty() && !day.matches(input.collectionDate)) fail("collectionDate","Data da coleta inválida")
        val answers = linkedMapOf<String,String>(); val details = linkedMapOf<String,String>(); val multi = linkedMapOf<String,List<String>>()
        for (q in BirthCatalog.questions) {
            if (q.type == "multi") {
                val values = q.options!!.filter { it in input.multi[q.key].orEmpty() }
                if (values.isNotEmpty()) multi[q.key] = values
                continue
            }
            val a = input.answers[q.key]
            if (a.isNullOrEmpty()) continue
            if (a !in (if (q.type == "risk") q.options!! else listOf("SIM","NÃO"))) fail("answers","Resposta inválida em \"${q.label}\"")
            answers[q.key] = a
            val d = input.details[q.key]?.let(::scalarText)
            if (q.detail != null && a == "SIM" && !d.isNullOrBlank()) details[q.key] =
                if (q.detail == "qty") d.replace(Regex("[^0-9]"),"").take(5) else d.trim().take(120)
        }
        fun number(v: Any?, max: Double): Double? {
            if (v == null || v == "") return null
            val text = scalarText(v).replaceFirst(',','.').trim()
            // Number('   ') is zero in the prototype.
            val n = when {
                text.isEmpty() -> 0.0
                Regex("[+-]?(?:[0-9]+\\.?[0-9]*|\\.[0-9]+)(?:[eE][+-]?[0-9]+)?").matches(text) -> text.toDoubleOrNull()
                Regex("0[xX][0-9a-fA-F]+").matches(text) -> java.math.BigInteger(text.drop(2),16).toDouble()
                Regex("0[bB][01]+").matches(text) -> java.math.BigInteger(text.drop(2),2).toDouble()
                Regex("0[oO][0-7]+").matches(text) -> java.math.BigInteger(text.drop(2),8).toDouble()
                else -> null
            }
            if (n == null || !n.isFinite() || n < 0 || n > max) fail("bloodLoss","Perda sanguínea inválida")
            return n
        }
        return input.copy(collectionDate = input.collectionDate?.ifEmpty { null },
            initials = com.nsp.dashboard.shared.domain.PatientInitials.of(input.initials.orEmpty()).take(12).ifEmpty { null },
            record = input.record.orEmpty().replace(Regex("[^0-9]"),"").take(12).ifEmpty { null },
            answers = answers, details = details, multi = multi,
            bloodLossMl = number(input.bloodLossMl,10000.0), bloodLossIc = number(input.bloodLossIc,10.0))
    }
}
