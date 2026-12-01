package com.nsp.dashboard.monitoring.usecase.query

import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.monitoring.usecase.port.MonitoringRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

/** Quem enviou e quem aprovou o monitoramento da unidade no mês. Só nomes e horários: nunca fichas de paciente. */
data class MonitoringApprovalInfo(val sectorId: UUID, val competence: String, val responsibleName: String,
    val sentByName: String?, val sentAt: Instant?, val approvedByName: String?, val approvedAt: Instant?)

/** Superfície pública mínima para o Dashboard dizer "de onde vem este número" (quem vê o Dashboard já vê os números aprovados). */
@Component
class GetMonitoringApprovalQuery(private val repository: MonitoringRepositoryPort, private val current: CurrentUserProvider) {
    @Transactional(readOnly = true)
    fun execute(competence: String, sectorId: UUID): MonitoringApprovalInfo? {
        current.require()
        val unit = repository.distributions(competence).find { it.sectorId == sectorId } ?: return null
        return MonitoringApprovalInfo(sectorId, competence, unit.responsible.name, unit.sent?.byName, unit.sent?.at, unit.approved?.byName, unit.approved?.at)
    }
}
