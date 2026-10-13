package com.nsp.dashboard.development.usecase.command

import com.nsp.dashboard.development.usecase.port.DevelopmentSeedSourcePort
import com.nsp.dashboard.organization.usecase.command.SeedOrganizationUseCase
import com.nsp.dashboard.indicators.usecase.command.SeedIndicatorLaunchesUseCase
import com.nsp.dashboard.notifications.usecase.command.SeedNotificationLaunchesUseCase
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

@Component
@Profile("dev")
class LoadDevelopmentSeedUseCase(private val source: DevelopmentSeedSourcePort, private val organization: SeedOrganizationUseCase,
    private val indicators: SeedIndicatorLaunchesUseCase, private val notifications: SeedNotificationLaunchesUseCase) {
    @Transactional
    fun execute() {
        val seed = source.read()
        organization.execute(seed.organization)
        seed.indicators.forEach { (kind, inputs) -> indicators.execute(kind, inputs) }
        seed.notifications.forEach { (kind, inputs) -> notifications.execute(kind, inputs) }
    }
}
