package com.nsp.dashboard.shared.domain

import java.text.Normalizer
import java.util.Locale

/**
 * Grafias do mesmo nome: ignora acento, maiúscula, pontuação e plural simples
 * ("FALHAS NA ASSISTENCIA" = "Falha na assistência"; "IDENTIFICAÇÕES" = "IDENTIFICAÇÃO"; "PROFISSIONAIS" = "PROFISSIONAL").
 * O frontend usa a mesma regra em `sameNameKey` (reporting/domain/dashboardReport.ts).
 */
object SameName {
    fun key(name: String): String = Normalizer.normalize(name, Normalizer.Form.NFD).replace(Regex("[\\u0300-\\u036f]"), "")
        .uppercase(Locale.ROOT).split(Regex("[^A-Z0-9]+")).filter { it.isNotEmpty() }.joinToString(" ") { sameWord[it] ?: singular(it) }

    /**
     * Erros de digitação e siglas do mesmo evento que o relatório de inconsistências do NQSP (26/10) pediu para
     * somar: "INFRASESTRUTURA", "PROFFISIONAL" e PAV/PAVM (pneumonia associada à ventilação mecânica).
     */
    private val sameWord = mapOf("INFRASESTRUTURA" to "INFRAESTRUTURA", "PROFFISIONAL" to "PROFISSIONAL", "PAVM" to "PAV")

    private fun singular(word: String) = when {
        word.length > 4 && word.endsWith("OES") -> word.dropLast(3) + "AO"
        word.length > 4 && word.endsWith("AIS") -> word.dropLast(3) + "AL"
        word.length >= 3 && word.endsWith("S") -> word.dropLast(1)
        else -> word
    }
}
