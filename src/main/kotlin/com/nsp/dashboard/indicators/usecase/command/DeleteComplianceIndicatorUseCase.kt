package com.nsp.dashboard.indicators.usecase.command

import com.nsp.dashboard.indicators.domain.IndicatorKind
import com.nsp.dashboard.indicators.usecase.port.IndicatorRepositoryPort
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import com.nsp.dashboard.organization.domain.policy.PeriodLaunchPolicy
import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.*
import com.nsp.dashboard.shared.domain.NotFoundException
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Component
class DeleteComplianceIndicatorUseCase(private val records: IndicatorRepositoryPort, private val organization: OrganizationLookupPort, private val audit: RegisterAuditEntryUseCase) {
    @Transactional
    fun execute(id: UUID) {
        val kind = IndicatorKind.COMPLIANCE
        val record = records.findById(kind, id) ?: throw NotFoundException(kind.resource, id)
        val period = organization.resolvePeriodForLaunch(record.periodId)
        PeriodLaunchPolicy.requireOpen(period.status)
        if (records.findById(kind, id) == null) throw NotFoundException(kind.resource, id)
        records.delete(kind, id)
        // não observado: exclusão exigida pelo critério; texto segue o padrão da auditoria.
        audit.execute(RegisterAuditEntryInput(AuditAction.DELETE, kind.resource, "Removeu indicador de compliance", period.month, period.year, period.sector.name))
    }
}
