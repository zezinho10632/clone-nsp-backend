package com.nsp.dashboard.reporting.domain.policy

/** Percentuais são os gravados, inclusive null no histórico; nunca derivados das contagens. */
class IndicatorCalculationPolicy {
    fun recorded(values: Map<String, Double?>): Map<String, Double?> = LinkedHashMap(values)

    // não observado: geral usa média dos percentuais gravados, excluindo valores ausentes.
    fun aggregate(values: List<Map<String, Double?>>): Map<String, Double?>? = values.takeIf { it.isNotEmpty() }?.let {
        it.flatMap { v -> v.keys }.distinct().associateWith { key ->
            it.mapNotNull { v -> v[key] }.takeIf { v -> v.isNotEmpty() }?.average()
        }
    }
}
