package com.nsp.dashboard.indicators.usecase.command

import com.nsp.dashboard.indicators.domain.*
import com.nsp.dashboard.indicators.usecase.port.IndicatorRepositoryPort
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

@Component
@Profile("dev")
class SeedIndicatorLaunchesUseCase(private val repository: IndicatorRepositoryPort, private val organization: OrganizationLookupPort, private val clock: Clock) {
    @Transactional
    fun execute(kind: IndicatorKind, inputs: List<IndicatorInput>) {
        inputs.forEach { input ->
            check(organization.resolvePeriod(input.periodId).sector.id == input.sectorId)
            if (repository.findByPeriod(kind, input.periodId) == null)
                repository.insert(kind, IndicatorRecords.create(kind, input.periodId, input.sectorId, input.values, null, clock.instant()))
        }
    }
}
