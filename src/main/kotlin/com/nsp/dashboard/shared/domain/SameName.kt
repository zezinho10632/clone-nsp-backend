package com.nsp.dashboard.shared.domain

import java.text.Normalizer
import java.util.Locale

/**
 * Grafias do mesmo nome: ignora acento, maiúscula, pontuação e plural simples
 * ("FALHAS NA ASSISTENCIA" = "Falha na assistência"; "IDENTIFICAÇÕES" = "IDENTIFICAÇÃO").
 * O frontend usa a mesma regra em `sameNameKey` (reporting/domain/dashboardReport.ts).
 */
object SameName {
    fun key(name: String): String = Normalizer.normalize(name, Normalizer.Form.NFD).replace(Regex("[\\u0300-\\u036f]"), "")
        .uppercase(Locale.ROOT).split(Regex("[^A-Z0-9]+")).filter { it.isNotEmpty() }.joinToString(" ") { singular(it) }

    private fun singular(word: String) = when {
        word.length > 4 && word.endsWith("OES") -> word.dropLast(3) + "AO"
        word.length >= 3 && word.endsWith("S") -> word.dropLast(1)
        else -> word
    }
}
