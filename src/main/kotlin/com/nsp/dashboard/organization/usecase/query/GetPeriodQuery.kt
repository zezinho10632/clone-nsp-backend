package com.nsp.dashboard.organization.usecase.query

import com.nsp.dashboard.organization.domain.OrganizationErrors
import com.nsp.dashboard.organization.usecase.port.PeriodRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Component
class GetPeriodQuery(private val periods: PeriodRepositoryPort) {
    @Transactional(readOnly = true)
    fun execute(id: UUID) = periods.findById(id) ?: throw OrganizationErrors.periodNotFound(id)
}
