package com.nsp.dashboard.monitoring.usecase.command

import com.nsp.dashboard.monitoring.usecase.authorization.MonitoringAccessPolicy
import com.nsp.dashboard.monitoring.usecase.port.MonitoringRepositoryPort
import com.nsp.dashboard.shared.domain.ConflictException
import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.*
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Component
class DeleteMonitoringDistributionUseCase(private val repository: MonitoringRepositoryPort, private val access: MonitoringAccessPolicy, private val audit: RegisterAuditEntryUseCase) {
    @Transactional
    fun execute(competence: String, sectorId: UUID) {
        access.require("DISTRIBUTION_MANAGE")
        val unit = access.unit(competence, sectorId, lock = true)
        if (unit.sent != null || repository.entries(listOf(unit.periodId)).isNotEmpty() || repository.fixes(listOf(unit.periodId)).isNotEmpty()) throw ConflictException("Unidade com lançamentos ou envio não pode ser removida; troque o responsável")
        repository.deleteDistribution(unit.periodId)
        val period = access.period(competence, sectorId)
        audit.execute(RegisterAuditEntryInput(AuditAction.DELETE, "MonitoringDistribution", "Removeu distribuição", period.month, period.year, period.sector.name))
    }
}
