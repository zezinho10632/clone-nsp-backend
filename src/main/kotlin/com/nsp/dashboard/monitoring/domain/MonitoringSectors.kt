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
 * UTI NEONATAL, UCINCO e UCINCA (nome sem acento, caixa e espaços) usam o perfil `neonatal` em todas as competências; 3A e 3B, só a partir
 * de 2026-11 (`threeABNeonatalFrom`, 07/11/2026, Douglas); todos os demais, e 3A/3B antes disso, o `standard`.
 */
object MonitoringProfiles {
    const val standard = "standard"
    const val neonatal = "neonatal"
    const val threeABNeonatalFrom = "2026-11"
    val all = listOf(standard, neonatal)
    private val neonatalSectors = setOf("UTINEONATAL", "UCINCO", "UCINCA")
    private val neonatalFromThreeABDate = setOf("3A", "3B")

    fun key(name: String): String =
        Normalizer.normalize(name, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").uppercase().replace(Regex("\\s+"), "")
    /** `competence` = "AAAA-MM" (comparação de texto, como nas demais regras por mês). */
    fun of(sectorName: String, competence: String): String {
        val key = key(sectorName)
        return if (key in neonatalSectors || (key in neonatalFromThreeABDate && competence >= threeABNeonatalFrom)) neonatal else standard
    }
}
