package com.nsp.dashboard.development

import com.nsp.dashboard.organization.usecase.port.*
import com.nsp.dashboard.organization.domain.PeriodStatus
import com.nsp.dashboard.indicators.domain.*
import com.nsp.dashboard.indicators.usecase.command.*
import com.nsp.dashboard.indicators.usecase.port.IndicatorRepositoryPort
import com.nsp.dashboard.notifications.domain.*
import com.nsp.dashboard.notifications.usecase.command.*
import com.nsp.dashboard.notifications.usecase.port.NotificationRepositoryPort
import io.mockk.*
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.*

class SeedLaunchesUseCaseTest {
    private val clock=Clock.fixed(Instant.parse("2030-01-01T00:00:00Z"),ZoneOffset.UTC)
    private val organization=mockk<OrganizationLookupPort>()
    private val sector=SectorReference(UUID.randomUUID(),"Ala Fictícia",true)
    private val period=PeriodReference(UUID.randomUUID(),sector,1,2030,PeriodStatus.OPEN,true)
    @Test fun `seed de indicadores preserva registro existente e autor nulo de dados ficticios`() {
        val repository=mockk<IndicatorRepositoryPort>()
        val input=IndicatorInput(period.id,sector.id,mapOf("assessedOnAdmission" to 80.0,"lowRisk" to 70.0,"mediumRisk" to 20.0,"highRisk" to 10.0))
        val existing=IndicatorRecords.create(IndicatorKind.FALL_RISK,period.id,sector.id,input.values,null,clock.instant())
        every { organization.resolvePeriod(period.id) } returns period
        every { repository.findByPeriod(IndicatorKind.FALL_RISK,period.id) } returns existing
        val seed=SeedIndicatorLaunchesUseCase(repository,organization,clock)
        seed.execute(IndicatorKind.FALL_RISK,listOf(input)); verify(exactly=0) { repository.insert(any(),any()); repository.update(any(),any()) }
        every { repository.findByPeriod(IndicatorKind.FALL_RISK,period.id) } returns null
        every { repository.insert(any(),any()) } returns true
        seed.execute(IndicatorKind.FALL_RISK,listOf(input))
        verify(exactly=1) { repository.insert(IndicatorKind.FALL_RISK,match { it.createdBy==null && it.periodId==period.id && it.values()==input.values }) }
    }
    @Test fun `seed de notificacoes nao atualiza edicoes e valida vinculo com competencia`() {
        val repository=mockk<NotificationRepositoryPort>()
        val input=NotificationInput(sector.id,period.id,values=mapOf("totalQuantity" to 5))
        val existing=NotificationRecords.create(NotificationKind.TOTAL,period.id,sector.id,null,input.values,null,clock.instant())
        every { organization.resolvePeriod(period.id) } returns period
        every { repository.findByKey(NotificationKind.TOTAL,input) } returns existing
        val seed=SeedNotificationLaunchesUseCase(repository,organization,clock)
        seed.execute(NotificationKind.TOTAL,listOf(input)); verify(exactly=0) { repository.insert(any(),any()); repository.update(any(),any()) }
        assertFailsWith<IllegalStateException> { seed.execute(NotificationKind.TOTAL,listOf(input.copy(sectorId=UUID.randomUUID()))) }
        every { repository.findByKey(NotificationKind.TOTAL,input) } returns null
        every { repository.insert(any(),any()) } returns true
        seed.execute(NotificationKind.TOTAL,listOf(input))
        verify(exactly=1) { repository.insert(NotificationKind.TOTAL,match { it.createdBy==null && it.periodId==period.id && it.values()==input.values }) }
    }
}
