package com.nsp.dashboard.notifications.usecase.command

import com.nsp.dashboard.notifications.domain.*
import com.nsp.dashboard.notifications.usecase.port.NotificationRepositoryPort
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

@Component
@Profile("dev")
class SeedNotificationLaunchesUseCase(private val repository: NotificationRepositoryPort, private val organization: OrganizationLookupPort, private val clock: Clock) {
    @Transactional
    fun execute(kind: NotificationKind, inputs: List<NotificationInput>) {
        inputs.forEach { input ->
            check(organization.resolvePeriod(input.periodId!!).sector.id == input.sectorId)
            if (repository.findByKey(kind, input) == null)
                repository.insert(kind, NotificationRecords.create(kind, input.periodId, input.sectorId, input.year, input.values, null, clock.instant()))
        }
    }
}
