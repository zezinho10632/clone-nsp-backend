package com.nsp.dashboard.development

import com.nsp.dashboard.development.adapter.seed.JsonDevelopmentSeedSource
import com.nsp.dashboard.development.usecase.command.LoadDevelopmentSeedUseCase
import com.nsp.dashboard.development.usecase.port.DevelopmentSeedSourcePort
import com.nsp.dashboard.organization.usecase.command.SeedOrganizationUseCase
import com.nsp.dashboard.indicators.domain.IndicatorKind
import com.nsp.dashboard.indicators.domain.IndicatorPercentages
import com.nsp.dashboard.indicators.usecase.command.SeedIndicatorLaunchesUseCase
import com.nsp.dashboard.notifications.domain.NotificationValues
import com.nsp.dashboard.notifications.usecase.command.SeedNotificationLaunchesUseCase
import io.mockk.*
import org.junit.jupiter.api.Test
import tools.jackson.module.kotlin.jacksonObjectMapper
import kotlin.test.*

class DevelopmentSeedSourceTest {
    @Test fun `JSON ficticio tem integridade referencial sem fabricar metas de admissao`() {
        val seed=JsonDevelopmentSeedSource(jacksonObjectMapper()).read()
        assertEquals(30,seed.organization.sectors.size); assertEquals(732,seed.organization.periods.size)
        val sectors=seed.organization.sectors.map { it.id }.toSet(); val periods=seed.organization.periods.associateBy { it.id }
        assertTrue(seed.organization.periods.all { it.sectorId in sectors })
        seed.indicators.forEach { (kind,inputs) -> inputs.forEach { input ->
            assertEquals(input.sectorId,periods.getValue(input.periodId).sectorId)
            IndicatorPercentages.validateLaunch(kind,input.values)
            if (kind==IndicatorKind.COMPLIANCE) { assertNull(input.values["fallRiskAssessmentAdmission"]); assertNull(input.values["pressureInjuryRiskAssessmentAdmission"]) }
        } }
        seed.notifications.forEach { (kind,inputs) -> inputs.forEach { input ->
            assertEquals(input.sectorId,periods.getValue(input.periodId!!).sectorId); NotificationValues.validateLaunch(kind,input.values)
        } }
    }
    @Test fun `orquestracao usa APIs publicas dos donos na ordem das dependencias`() {
        val data=JsonDevelopmentSeedSource(jacksonObjectMapper()).read()
        val source=mockk<DevelopmentSeedSourcePort> { every { read() } returns data }
        val organization=mockk<SeedOrganizationUseCase>(relaxed=true)
        val indicators=mockk<SeedIndicatorLaunchesUseCase>(relaxed=true)
        val notifications=mockk<SeedNotificationLaunchesUseCase>(relaxed=true)
        LoadDevelopmentSeedUseCase(source,organization,indicators,notifications).execute()
        verifyOrder { organization.execute(data.organization); indicators.execute(any(),any()); notifications.execute(any(),any()) }
        verify(exactly=3) { indicators.execute(any(),any()) }; verify(exactly=6) { notifications.execute(any(),any()) }
    }
}
