package com.nsp.dashboard.reporting.domain.policy

/** Percentuais são os gravados, inclusive null no histórico; nunca derivados das contagens. */
class IndicatorCalculationPolicy {
    // Lançamento com todos os campos em zero não é medição: o original guardou meses inteiros assim
    // (ex.: 11 UTIs de ago a out/2026, com risco alto, médio e baixo todos 0). Dado ausente não é zero.
    fun recorded(values: Map<String, Double?>): Map<String, Double?> =
        if (values.values.any { it != null } && values.values.all { it == null || it == 0.0 }) values.mapValuesTo(LinkedHashMap()) { null }
        else LinkedHashMap(values)

    // não observado: geral usa média dos percentuais gravados, excluindo valores ausentes.
    fun aggregate(values: List<Map<String, Double?>>): Map<String, Double?>? = values.takeIf { it.isNotEmpty() }?.let {
        it.flatMap { v -> v.keys }.distinct().associateWith { key ->
            it.mapNotNull { v -> v[key] }.takeIf { v -> v.isNotEmpty() }?.average()
        }
    }
}
