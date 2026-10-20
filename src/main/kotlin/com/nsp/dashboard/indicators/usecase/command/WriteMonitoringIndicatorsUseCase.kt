package com.nsp.dashboard.indicators.usecase.command

import com.nsp.dashboard.indicators.domain.*
import com.nsp.dashboard.indicators.usecase.port.IndicatorRepositoryPort
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.*
import com.nsp.dashboard.shared.domain.AccessDeniedException
import com.nsp.dashboard.shared.domain.ValidationException
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.util.UUID

/** Contrato público exclusivo da materialização do monitoramento, aceita percentuais ausentes. */
data class WriteMonitoringIndicatorsInput(val periodId: UUID, val sectorId: UUID, val complianceIndicator: Map<String, Double?>, val fallRisk: Map<String, Double?>, val pressureInjuryRisk: Map<String, Double?>)

@Component
class WriteMonitoringIndicatorsUseCase(
    private val records: IndicatorRepositoryPort, private val organization: OrganizationLookupPort,
    private val current: CurrentUserProvider, private val audit: RegisterAuditEntryUseCase, private val clock: Clock,
) {
    @Transactional(propagation = Propagation.MANDATORY)
    fun execute(input: WriteMonitoringIndicatorsInput) {
        val period = organization.resolvePeriodForLaunch(input.periodId)
        if (period.sector.id != input.sectorId) throw ValidationException("sectorId", "Setor deve ser o setor do período")
        val user = current.require()
        if (period.status.name == "CLOSED" && user.role != Role.ADMIN) throw AccessDeniedException()
        for ((kind, values) in listOf(IndicatorKind.COMPLIANCE to input.complianceIndicator, IndicatorKind.FALL_RISK to input.fallRisk, IndicatorKind.PRESSURE_INJURY to input.pressureInjuryRisk)) {
            IndicatorPercentages.validate(values)
            val old = records.findByPeriod(kind, input.periodId)
            if (old == null) records.insert(kind, IndicatorRecords.create(kind, input.periodId, input.sectorId, values, user.id, clock.instant(), requireAll = false))
            else records.update(kind, old.overwrite(values, clock.instant()))
        }
        records.markMonitoringOwned(input.periodId, user.id, clock.instant())
        audit.execute(RegisterAuditEntryInput(AuditAction.UPDATE, "ComplianceIndicator", "Conformidade calculada a partir dos lançamentos do monitoramento", period.month, period.year, period.sector.name))
    }
}
