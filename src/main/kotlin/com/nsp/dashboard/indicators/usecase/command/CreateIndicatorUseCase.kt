package com.nsp.dashboard.indicators.usecase.command

import com.nsp.dashboard.indicators.domain.*
import com.nsp.dashboard.indicators.usecase.port.IndicatorRepositoryPort
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import com.nsp.dashboard.organization.domain.policy.PeriodLaunchPolicy
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.*
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

@Component
class CreateIndicatorUseCase(
    private val records: IndicatorRepositoryPort,
    private val organization: OrganizationLookupPort,
    private val currentUser: CurrentUserProvider,
    private val clock: Clock,
    private val audit: RegisterAuditEntryUseCase,
) {
    @Transactional
    fun execute(kind: IndicatorKind, input: IndicatorInput): IndicatorRecord {
        val requireAll = kind != IndicatorKind.COMPLIANCE
        IndicatorPercentages.validateLaunch(kind, input.values, requireAll)
        val period = organization.resolvePeriodForLaunch(input.periodId)
        if (period.sector.id != input.sectorId) throw IndicatorValidationException("sectorId", "Setor deve ser o setor do período") // não observado
        PeriodLaunchPolicy.requireOpen(period.status)
        records.findByPeriod(kind, period.id)?.let { throw DuplicateIndicatorException(it) }
        val record = IndicatorRecords.create(kind, period.id, period.sector.id, input.values, currentUser.require().id, clock.instant(), requireAll)
        if (!records.insert(kind, record)) throw DuplicateIndicatorException(records.findByPeriod(kind, period.id)!!)
        // não observado: textos individuais de queda/lesão seguem o registro observado de compliance.
        val text = if (kind == IndicatorKind.COMPLIANCE) "Registrou indicador de compliance" else "Registrou indicador de ${kind.auditLabel}"
        audit.execute(RegisterAuditEntryInput(AuditAction.INSERT, kind.resource, text, period.month, period.year, period.sector.name))
        return record
    }
}
