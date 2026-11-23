package com.nsp.dashboard.monitoring.domain

import com.nsp.dashboard.shared.domain.ValidationException
import java.text.Normalizer
import java.time.Instant
import java.util.UUID

object MonitoringSectors {
    /**
     * Sugestão pelo nome, usada só enquanto ninguém definiu o tipo da unidade em "Regras por unidade":
     * nome do setor, sem acento, caixa e espaços extras, com a palavra "UTI" (não casa "UTILIDADES").
     */
    fun isIntensiveCare(name: String): Boolean =
        Normalizer.normalize(name, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").uppercase()
            .split(Regex("[^A-Z0-9]+")).contains("UTI")
}

/** Perfis de perguntas do monitoramento. Qual unidade usa qual perfil, e desde quando, está em [MonitoringSectorRules]. */
object MonitoringProfiles {
    const val standard = "standard"
    const val neonatal = "neonatal"
    val all = listOf(standard, neonatal)

    fun key(name: String): String =
        Normalizer.normalize(name, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").uppercase().replace(Regex("\\s+"), "")
}

object MonitoringUnitTypes {
    const val intensiveCare = "INTENSIVE_CARE"
    const val ward = "WARD"
    val all = listOf(intensiveCare, ward)
}

/** Regras que o administrador define por unidade (22/11/2026, Zezinho: o Douglas deixa de ditar a regra de cada unidade). */
enum class MonitoringSectorRuleKind(val values: List<String>, val label: String) {
    /** UTI ou enfermaria: decide o que a Meta 05 exige para contar como concluída e a "Fonte:" do boletim. */
    UNIT_TYPE(MonitoringUnitTypes.all, "Tipo da unidade"),
    /** Conjunto de perguntas da ficha do paciente. */
    QUESTION_PROFILE(MonitoringProfiles.all, "Perguntas do monitoramento"),
}

/** `validFrom` = primeira competência ("AAAA-MM") em que o valor vale; nulo = desde sempre. `by` nulo = gravada pela migration. */
data class MonitoringSectorRule(
    val sectorId: UUID, val kind: MonitoringSectorRuleKind, val value: String, val validFrom: String?,
    val by: UUID?, val byName: String, val at: Instant,
) {
    init {
        if (value !in kind.values) throw ValidationException("value", "Valor inválido para a regra ${kind.label}")
        validFrom?.let(MonitoringCompetence::parse)
    }
}

/** O que vale para uma unidade numa competência. `typeDefined` falso = tipo ainda sugerido pelo nome, a conferir. */
data class MonitoringUnitRules(val profile: String, val intensiveCare: Boolean, val typeDefined: Boolean = true) {
    companion object { val standard = MonitoringUnitRules(MonitoringProfiles.standard, false) }
}

/**
 * Único lugar que responde qual regra vale para a unidade no mês: a mais recente com início até a competência.
 * Mudar uma regra nunca altera competências anteriores ao "vale a partir de".
 * Sem regra gravada: perfil padrão; tipo sugerido pelo nome ([MonitoringSectors.isIntensiveCare]).
 */
class MonitoringSectorRules(val rules: List<MonitoringSectorRule>) {
    private val bySector = rules.groupBy { it.sectorId to it.kind }

    fun history(sectorId: UUID, kind: MonitoringSectorRuleKind): List<MonitoringSectorRule> =
        bySector[sectorId to kind].orEmpty().sortedBy { it.validFrom.orEmpty() }

    /** Comparação de texto em "AAAA-MM", como nas demais regras por mês. */
    fun inForce(sectorId: UUID, kind: MonitoringSectorRuleKind, competence: String): MonitoringSectorRule? =
        history(sectorId, kind).lastOrNull { it.validFrom == null || it.validFrom <= competence }

    fun of(sectorId: UUID, sectorName: String, competence: String): MonitoringUnitRules {
        val type = inForce(sectorId, MonitoringSectorRuleKind.UNIT_TYPE, competence)?.value
        return MonitoringUnitRules(
            profile = inForce(sectorId, MonitoringSectorRuleKind.QUESTION_PROFILE, competence)?.value ?: MonitoringProfiles.standard,
            intensiveCare = type?.let { it == MonitoringUnitTypes.intensiveCare } ?: MonitoringSectors.isIntensiveCare(sectorName),
            typeDefined = type != null,
        )
    }

    companion object { val none = MonitoringSectorRules(emptyList()) }
}
