package com.nsp.dashboard.development.usecase.port

import com.nsp.dashboard.organization.usecase.command.SeedOrganizationInput
import com.nsp.dashboard.indicators.domain.IndicatorKind
import com.nsp.dashboard.indicators.usecase.command.IndicatorInput
import com.nsp.dashboard.notifications.domain.NotificationKind
import com.nsp.dashboard.notifications.usecase.command.NotificationInput

data class DevelopmentSeed(val organization: SeedOrganizationInput, val indicators: Map<IndicatorKind, List<IndicatorInput>>, val notifications: Map<NotificationKind, List<NotificationInput>>)
interface DevelopmentSeedSourcePort { fun read(): DevelopmentSeed }
