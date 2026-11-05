package com.nsp.dashboard.indicators.usecase.command

import com.nsp.dashboard.indicators.domain.*
import com.nsp.dashboard.indicators.usecase.port.IndicatorRepositoryPort
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import com.nsp.dashboard.organization.domain.policy.PeriodLaunchPolicy
import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.*
import com.nsp.dashboard.shared.domain.NotFoundException
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import com.nsp.dashboard.shared.domain.RecordVersion
import java.time.Clock
import java.time.Instant
import java.util.UUID

@Component
class UpdateFallRiskAssessmentUseCase(
    private val records: IndicatorRepositoryPort,
    private val organization: OrganizationLookupPort,
    private val clock: Clock,
    private val audit: RegisterAuditEntryUseCase,
) {
    @Transactional
    fun execute(id: UUID, values: Map<String, Double?>, baseUpdatedAt: Instant? = null): IndicatorRecord {
        IndicatorPercentages.validate(values)
        val kind = IndicatorKind.FALL_RISK
        val found = records.findById(kind, id) ?: throw NotFoundException(kind.resource, id)
        val period = organization.resolvePeriodForLaunch(found.periodId)
        val old = records.findById(kind, id) ?: throw NotFoundException(kind.resource, id)
        PeriodLaunchPolicy.requireOpen(period.status)
        old.updatedAt?.let { RecordVersion.requireBase(baseUpdatedAt, it) }
        val updated = old.overwrite(old.values() + values, clock.instant())
        records.update(kind, updated)
        val labels = linkedMapOf("assessedOnAdmission" to "admissão", "highRisk" to "alto", "mediumRisk" to "médio", "lowRisk" to "baixo")
        val changes = labels.entries.joinToString { (field, label) -> "$label ${old.values()[field]} → ${updated.values()[field]}" }
        audit.execute(RegisterAuditEntryInput(AuditAction.UPDATE, kind.resource, "Atualizou risco de queda: $changes", period.month, period.year, period.sector.name))
        return updated
    }
}
