package com.nsp.dashboard.reporting.domain

import java.time.Instant
import java.time.YearMonth
import java.util.UUID

/** Os 8 indicadores de conformidade que têm meta no Dashboard; a chave é a mesma do Dashboard (`ComplianceKey`). */
enum class DashboardGoalIndicator(val key: String, val label: String) {
    COMPLETE_WRISTBAND("completeWristband", "Pulseira completa"),
    PATIENT_COMMUNICATION("patientCommunication", "Comunicação com o paciente"),
    MEDICATION_IDENTIFIED("medicationIdentified", "Medicação identificada corretamente"),
    HAND_HYGIENE("handHygieneAdherence", "Adesão à higiene das mãos"),
    FALL_RISK_ADMISSION("fallRiskAssessmentAdmission", "Avaliação de risco de queda na admissão"),
    FALL_RISK_DAILY("fallRiskAssessment", "Avaliação de risco de queda diária"),
    PRESSURE_INJURY_ADMISSION("pressureInjuryRiskAssessmentAdmission", "Avaliação de risco de LP na admissão"),
    PRESSURE_INJURY_DAILY("pressureInjuryRiskAssessment", "Avaliação de risco de LP diária");

    companion object {
        fun of(key: String): DashboardGoalIndicator = entries.find { it.key == key } ?: throw DashboardGoalInvalid("indicator", "Indicador desconhecido: $key")
    }
}

class DashboardGoalInvalid(val field: String, message: String) : RuntimeException(message)

/** `validFrom` nulo = vale desde sempre (a carga da V41). */
data class DashboardGoal(val indicator: DashboardGoalIndicator, val value: Int, val validFrom: String?, val by: UUID?, val byName: String, val at: Instant)

/** Cor do mês frente à meta: a mesma regra do Relatório IA (`reportStatus` no front): na meta, perto (até 10 pontos abaixo) ou abaixo. */
enum class GoalBand {
    ON_GOAL, NEAR, BELOW;

    companion object {
        fun of(value: Double, goal: Int) = if (value >= goal) ON_GOAL else if (value >= goal - 10) NEAR else BELOW
    }
}

object GoalCompetence {
    private val format = Regex("^\\d{4}-(0[1-9]|1[0-2])$")
    fun parse(value: String): YearMonth {
        if (!format.matches(value)) throw DashboardGoalInvalid("competence", "Informe o mês como AAAA-MM")
        return YearMonth.parse(value)
    }
}

/**
 * Todas as linhas de metas. A meta em vigor num mês é a de maior "vale a partir de" até aquele mês; a sem início (a da V41) vale
 * antes de qualquer outra. Mudar uma meta nunca altera os meses anteriores ao início.
 */
class DashboardGoals(rows: List<DashboardGoal>) {
    private val rows = rows.sortedWith(compareBy({ it.indicator }, { it.validFrom ?: "" }))

    fun history(indicator: DashboardGoalIndicator) = rows.filter { it.indicator == indicator }

    fun inForce(indicator: DashboardGoalIndicator, competence: String): DashboardGoal? =
        history(indicator).lastOrNull { it.validFrom == null || it.validFrom <= competence }

    /** As 8 metas do mês; indicador sem nenhuma linha fica de fora (o front usa a reserva). */
    fun at(competence: String): Map<DashboardGoalIndicator, DashboardGoal> =
        DashboardGoalIndicator.entries.mapNotNull { indicator -> inForce(indicator, competence)?.let { indicator to it } }.toMap()

    /** Primeiro início posterior a `from` (a mudança seguinte), que limita até onde a mudança de agora alcança. */
    fun nextStart(indicator: DashboardGoalIndicator, from: String): String? = history(indicator).mapNotNull { it.validFrom }.filter { it > from }.minOrNull()
}
