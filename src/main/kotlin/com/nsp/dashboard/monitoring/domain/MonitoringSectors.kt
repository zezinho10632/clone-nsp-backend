package com.nsp.dashboard.monitoring.domain

import java.text.Normalizer

object MonitoringSectors {
    /** UTI = nome do setor, sem acento, caixa e espaços extras, com a palavra "UTI" (não casa "UTILIDADES"). */
    fun isIntensiveCare(name: String): Boolean =
        Normalizer.normalize(name, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").uppercase()
            .split(Regex("[^A-Z0-9]+")).contains("UTI")
}

/**
 * Perfil de perguntas do monitoramento (07/11/2026, Douglas): o único lugar com a regra de qual setor usa qual perfil.
 * UTI NEONATAL, UCINCO e UCINCA (nome sem acento, caixa e espaços) usam o perfil `neonatal`; todos os demais, o `standard`.
 */
object MonitoringProfiles {
    const val standard = "standard"
    const val neonatal = "neonatal"
    val all = listOf(standard, neonatal)
    private val neonatalSectors = setOf("UTINEONATAL", "UCINCO", "UCINCA")

    fun key(name: String): String =
        Normalizer.normalize(name, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").uppercase().replace(Regex("\\s+"), "")
    fun of(sectorName: String): String = if (key(sectorName) in neonatalSectors) neonatal else standard
}
