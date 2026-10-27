package com.nsp.dashboard.monitoring.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.*
import com.nsp.dashboard.monitoring.domain.*
import com.nsp.dashboard.monitoring.usecase.authorization.MonitoringAccessPolicy
import com.nsp.dashboard.monitoring.usecase.port.MonitoringRepositoryPort
import com.nsp.dashboard.shared.domain.ValidationException
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.temporal.ChronoUnit
import java.util.UUID

data class ApproveMonitoringUnitResult(val approved: MonitoringApproval, val result: MonitoringIndicatorResult)

/**
 * "Aprovar monitoramento" (reunião de 26/10/2026): quem distribui o monitoramento confere a unidade enviada e só então os
 * indicadores vão para o Dashboard.
 */
@Component
class ApproveMonitoringUnitUseCase(private val repository: MonitoringRepositoryPort, private val access: MonitoringAccessPolicy,
    private val publish: PublishMonitoringIndicatorsUseCase, private val audit: RegisterAuditEntryUseCase, private val clock: Clock) {
    @Transactional
    fun execute(competence: String, sectorId: UUID): ApproveMonitoringUnitResult {
        access.require("DISTRIBUTION_MANAGE")
        val unit = access.unit(competence, sectorId, lock = true)
        if (unit.sent == null) throw ValidationException("sectorId", "Esta unidade ainda não foi enviada pelo colaborador")
        val user = access.user()
        val approved = MonitoringApproval(clock.instant().truncatedTo(ChronoUnit.MICROS), user.id, user.name)
        val calculation = publish.execute(unit)
        repository.saveDistribution(unit.copy(approved = approved))
        val period = access.period(competence, sectorId)
        audit.execute(RegisterAuditEntryInput(AuditAction.UPDATE, "MonitoringDistribution",
            "Aprovou o monitoramento de ${period.sector.name} (${unit.responsible.name}) e enviou os indicadores ao Dashboard", period.month, period.year, period.sector.name))
        return ApproveMonitoringUnitResult(approved, calculation.result)
    }
}
