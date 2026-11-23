package com.nsp.dashboard.shared.spreadsheet

import java.text.Normalizer
import java.util.Locale

/**
 * Texto que a pessoa digita para confirmar o "apagar mês" (Cirurgia Segura e Parto Seguro): o mês por extenso,
 * "outubro de 2026". A comparação não diferencia maiúsculas, acentos nem espaços a mais; "2026-10" continua aceito.
 */
object MonthConfirmation {
    private val names = listOf("janeiro","fevereiro","março","abril","maio","junho","julho","agosto","setembro","outubro","novembro","dezembro")

    /** "2026-10" → "outubro de 2026". Competência fora do formato volta como veio. */
    fun text(competence: String): String {
        val name = competence.takeIf { Regex("\\d{4}-\\d{2}").matches(it) }?.takeLast(2)?.toInt()?.let { names.getOrNull(it - 1) }
        return if (name == null) competence else "$name de ${competence.take(4)}"
    }

    fun matches(typed: String?, competence: String): Boolean {
        val value = key(typed ?: return false)
        return value.isNotEmpty() && (value == key(text(competence)) || value == key(competence))
    }

    private fun key(text: String) = Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
        .lowercase(Locale.ROOT).trim().replace(Regex("\\s+"), " ")
}
