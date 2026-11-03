package com.nsp.dashboard.monitoring.domain

import java.text.Normalizer

object MonitoringSectors {
    /** UTI = nome do setor, sem acento, caixa e espaços extras, com a palavra "UTI" (não casa "UTILIDADES"). */
    fun isIntensiveCare(name: String): Boolean =
        Normalizer.normalize(name, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").uppercase()
            .split(Regex("[^A-Z0-9]+")).contains("UTI")
}
