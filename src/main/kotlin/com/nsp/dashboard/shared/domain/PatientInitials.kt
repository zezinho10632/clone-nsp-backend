package com.nsp.dashboard.shared.domain

import java.text.Normalizer
import java.util.Locale

/** LGPD, 03/11/2026. Converte entrada bruta; iniciais persistidas não devem ser reconvertidas. */
object PatientInitials {
    private val particles = setOf("DE", "DA", "DO", "DAS", "DOS", "E")
    fun of(name: String): String {
        val plain = Normalizer.normalize(name, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
        val parts = Regex("[A-Za-z]+").findAll(plain).map { it.value }.toList()
        // Pontos identificam partes já abreviadas, inclusive a inicial E.
        if (parts.isNotEmpty() && parts.all { it.length == 1 } && plain.contains('.')) return parts.joinToString("").uppercase(Locale.ROOT)
        return parts.map { it.uppercase(Locale.ROOT) }.filter { it !in particles }.joinToString("") { it.take(1) }
    }
}
