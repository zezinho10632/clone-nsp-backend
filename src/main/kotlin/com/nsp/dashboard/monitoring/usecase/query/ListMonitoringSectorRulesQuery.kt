package com.nsp.dashboard.monitoring.usecase.query

import com.nsp.dashboard.monitoring.domain.MonitoringCompetence
import com.nsp.dashboard.monitoring.domain.MonitoringSectorRule
import com.nsp.dashboard.monitoring.domain.MonitoringSectorRuleKind
import com.nsp.dashboard.monitoring.domain.MonitoringUnitRules
import com.nsp.dashboard.monitoring.usecase.authorization.MonitoringAccessPolicy
import com.nsp.dashboard.monitoring.usecase.port.MonitoringRepositoryPort
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import com.nsp.dashboard.organization.usecase.port.SectorReference
import com.nsp.dashboard.shared.domain.SameName
import org.springframework.stereotype.Component

/** `inForce` nulo = ninguém definiu: vale o padrão (perguntas) ou a sugestão pelo nome (tipo). */
data class MonitoringSectorRuleState(val inForce: MonitoringSectorRule?, val history: List<MonitoringSectorRule>)
data class MonitoringSectorRuleRow(val sector: SectorReference, val rules: MonitoringUnitRules, val states: Map<MonitoringSectorRuleKind, MonitoringSectorRuleState>)

/** Tela "Regras por unidade": as unidades ativas com a regra em vigor na competência e o histórico de cada regra. */
@Component
class ListMonitoringSectorRulesQuery(
    private val repository: MonitoringRepositoryPort, private val access: MonitoringAccessPolicy, private val organization: OrganizationLookupPort,
) {
    fun execute(competence: String): List<MonitoringSectorRuleRow> {
        access.require("FIELDS_MANAGE"); MonitoringCompetence.parse(competence)
        val rules = repository.sectorRules()
        return organization.listSectors().filter { it.active }.sortedBy { SameName.key(it.name) }.map { sector ->
            MonitoringSectorRuleRow(sector, rules.of(sector.id, sector.name, competence), MonitoringSectorRuleKind.entries.associateWith { kind ->
                MonitoringSectorRuleState(rules.inForce(sector.id, kind, competence), rules.history(sector.id, kind))
            })
        }
    }
}
