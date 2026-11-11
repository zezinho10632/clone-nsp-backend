package com.nsp.dashboard.monitoring.usecase.query

import com.nsp.dashboard.monitoring.domain.MonitoringCompetence
import com.nsp.dashboard.monitoring.usecase.authorization.MonitoringAccessPolicy
import com.nsp.dashboard.monitoring.usecase.port.MonitoringRepositoryPort
import org.springframework.stereotype.Component
import java.util.UUID

data class MonitoringOfflinePerson(val userId: UUID, val userName: String, val total: Int, val offline: Int)
data class MonitoringOfflineUnit(val sectorId: UUID, val sectorName: String, val total: Int, val offline: Int, val people: List<MonitoringOfflinePerson>)
data class MonitoringOfflineUsage(val competence: String, val total: Int, val offline: Int, val units: List<MonitoringOfflineUnit>)

/** Quantos lançamentos do mês chegaram pela fila do aparelho (modo offline), por unidade e por pessoa. Só leitura, sem dados de paciente. */
@Component
class GetMonitoringOfflineUsageQuery(private val repository: MonitoringRepositoryPort, private val access: MonitoringAccessPolicy) {
    fun execute(competence: String): MonitoringOfflineUsage {
        MonitoringCompetence.parse(competence)
        access.require("PANEL_VIEW")
        // Mesmo escopo do Painel: quem não vê todas as unidades só enxerga as distribuídas a si.
        val visible = repository.distributions(competence).filter(access::visibleInPanel).map { it.sectorId }.toSet()
        val units = repository.offlineUsage(competence).filter { it.sectorId in visible }.groupBy { it.sectorId }.map { (sectorId, rows) ->
            MonitoringOfflineUnit(sectorId, rows.first().sectorName, rows.sumOf { it.total }, rows.sumOf { it.offline },
                rows.map { MonitoringOfflinePerson(it.userId, it.userName, it.total, it.offline) }
                    .sortedWith(compareByDescending<MonitoringOfflinePerson> { it.offline }.thenBy { it.userName.lowercase() }))
        }.sortedWith(compareByDescending<MonitoringOfflineUnit> { it.offline }.thenBy { it.sectorName.lowercase() })
        return MonitoringOfflineUsage(competence, units.sumOf { it.total }, units.sumOf { it.offline }, units)
    }
}
