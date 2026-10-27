package com.nsp.dashboard.reporting.domain.policy

import com.nsp.dashboard.indicators.domain.IndicatorKind
import com.nsp.dashboard.indicators.domain.RiskLevels

/** Percentuais são os gravados, inclusive null no histórico; nunca derivados das contagens. */
class IndicatorCalculationPolicy {
    // Lançamento com todos os campos em zero não é medição: o original guardou meses inteiros assim
    // (ex.: 11 UTIs de ago a out/2026, com risco alto, médio e baixo todos 0). Dado ausente não é zero.
    fun recorded(values: Map<String, Double?>): Map<String, Double?> =
        if (values.values.any { it != null } && values.values.all { it == null || it == 0.0 }) values.mapValuesTo(LinkedHashMap()) { null }
        else LinkedHashMap(values)

    /**
     * Níveis de risco dividem os avaliados: numa unidade que preencheu algum nível, o nível em branco é 0%. Sem isso a
     * média de cada nível usa um conjunto diferente de unidades e o Geral passa de 100% (106% na LP, reunião de 26/10/2026).
     */
    fun riskLevels(kind: IndicatorKind, values: Map<String, Double?>): Map<String, Double?> {
        val levels = RiskLevels.fields(kind)
        if (levels.none { values[it] != null }) return values
        return values.mapValuesTo(LinkedHashMap()) { (key, value) -> if (key in levels) value ?: 0.0 else value }
    }

    // não observado: geral usa média dos percentuais gravados, excluindo valores ausentes.
    fun aggregate(values: List<Map<String, Double?>>): Map<String, Double?>? = values.takeIf { it.isNotEmpty() }?.let {
        it.flatMap { v -> v.keys }.distinct().associateWith { key ->
            it.mapNotNull { v -> v[key] }.takeIf { v -> v.isNotEmpty() }?.average()
        }
    }
}
