package com.nsp.dashboard.monitoring.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.monitoring.domain.MonitoringCompetence
import com.nsp.dashboard.monitoring.domain.MonitoringSectorRule
import com.nsp.dashboard.monitoring.domain.MonitoringSectorRuleKind
import com.nsp.dashboard.monitoring.usecase.authorization.MonitoringAccessPolicy
import com.nsp.dashboard.monitoring.usecase.port.MonitoringRepositoryPort
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import com.nsp.dashboard.shared.domain.ConflictException
import com.nsp.dashboard.shared.domain.ValidationException
import java.time.Clock
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.util.UUID
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

data class SetMonitoringSectorRuleInput(val sectorId: UUID, val kind: MonitoringSectorRuleKind, val value: String, val validFrom: String?)
/** Mês que passa a seguir o novo valor e já tem monitoramento da unidade. */
data class MonitoringSectorRuleAffectedMonth(val competence: String, val entries: Int, val sent: Boolean, val approved: Boolean)
data class MonitoringSectorRuleChange(val rule: MonitoringSectorRule, val affected: List<MonitoringSectorRuleAffectedMonth>) {
    /** Mês aprovado já foi ao Dashboard com a regra antiga: a mudança não pode alcançá-lo. */
    val blocked get() = affected.any { it.approved }
}

/**
 * Muda uma regra da unidade a partir de uma competência (22/11/2026, Zezinho). Os meses anteriores ao início não mudam.
 * `dry` = ensaio: devolve os meses alcançados sem gravar. Mês aprovado no intervalo recusa a mudança (o Dashboard ficaria com um
 * número e o Painel com outro); lançamentos de meses ainda não aprovados passam a ser lidos pela regra nova e voltam no ensaio como aviso.
 */
@Component
class SetMonitoringSectorRuleUseCase(
    private val repository: MonitoringRepositoryPort, private val access: MonitoringAccessPolicy, private val organization: OrganizationLookupPort,
    private val audit: RegisterAuditEntryUseCase, private val clock: Clock,
) {
    @Transactional
    fun execute(input: SetMonitoringSectorRuleInput, dry: Boolean = false): MonitoringSectorRuleChange {
        access.require("FIELDS_MANAGE")
        val sector = organization.resolveSector(input.sectorId)
        val rules = repository.sectorRules(); val history = rules.history(sector.id, input.kind)
        // "Desde sempre" só na primeira definição: depois disso toda mudança diz a partir de qual mês vale.
        if (input.validFrom == null && history.isNotEmpty()) throw ValidationException("validFrom", "Informe a partir de qual mês a regra vale")
        val user = access.user()
        val rule = MonitoringSectorRule(sector.id, input.kind, input.value, input.validFrom, user.id, user.name, clock.instant().truncatedTo(ChronoUnit.MICROS))
        val before = input.validFrom?.let { rules.inForce(sector.id, input.kind, it) }
        if (before != null && before.value == rule.value) throw ValidationException("value", "${sector.name} já usa esse valor nesse mês")
        val affected = affected(sector.id, input.validFrom, history.mapNotNull { it.validFrom }.filter { input.validFrom == null || it > input.validFrom }.minOrNull())
        val change = MonitoringSectorRuleChange(rule, affected)
        if (dry) return change
        if (change.blocked) throw ConflictException("${affected.filter { it.approved }.joinToString(", ") { it.competence }} já foi aprovado em ${sector.name}; escolha um mês posterior")
        repository.saveSectorRule(rule)
        val month = input.validFrom?.let(MonitoringCompetence::parse)
        audit.execute(RegisterAuditEntryInput(AuditAction.UPDATE, "MonitoringSectorRule",
            "${input.kind.label} de ${sector.name}: ${before?.value ?: "sem regra"} → ${rule.value}, ${input.validFrom?.let { "a partir de $it" } ?: "desde sempre"}",
            month?.monthValue, month?.year, sector.name))
        return change
    }

    /** Do início até a véspera da regra seguinte (ou o mês que vem); sem início, os últimos 24 meses. Só meses com distribuição da unidade. */
    private fun affected(sectorId: UUID, from: String?, nextStart: String?): List<MonitoringSectorRuleAffectedMonth> {
        val now = YearMonth.now(clock.withZone(ZoneOffset.UTC))
        val first = from?.let(MonitoringCompetence::parse) ?: now.minusMonths(24)
        val last = listOfNotNull(now.plusMonths(1), nextStart?.let(MonitoringCompetence::parse)?.minusMonths(1)).min()
        return generateSequence(first) { it.plusMonths(1) }.takeWhile { !it.isAfter(last) }.take(48).mapNotNull { month ->
            val competence = month.toString()
            repository.distributions(competence).find { it.sectorId == sectorId }?.let { unit ->
                MonitoringSectorRuleAffectedMonth(competence, repository.entries(listOf(unit.periodId)).size, unit.sent != null, unit.approved != null)
            }
        }.toList()
    }
}
