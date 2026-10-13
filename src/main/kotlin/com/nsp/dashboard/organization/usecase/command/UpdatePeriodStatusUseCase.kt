package com.nsp.dashboard.organization.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.organization.domain.*
import com.nsp.dashboard.organization.usecase.port.PeriodRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.util.UUID

data class UpdatePeriodStatusInput(val id: UUID, val status: PeriodStatus)

@Component
class UpdatePeriodStatusUseCase(
    private val periods: PeriodRepositoryPort,
    private val clock: Clock,
    private val audit: RegisterAuditEntryUseCase,
) {
    @Transactional
    fun execute(input: UpdatePeriodStatusInput): Period {
        val period = periods.findByIdForUpdate(input.id) ?: throw OrganizationErrors.periodNotFound(input.id)
        period.changeStatus(input.status, clock.instant())
        val saved = periods.save(period)
        val closed = saved.status == PeriodStatus.CLOSED
        audit.execute(RegisterAuditEntryInput(
            if (closed) AuditAction.CLOSE else AuditAction.REOPEN, "Period",
            "${if (closed) "Fechou" else "Reabriu"} período ${saved.month}/${saved.year}",
        ))
        return saved
    }
}
