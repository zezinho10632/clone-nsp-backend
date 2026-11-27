package com.nsp.dashboard.monitoring.usecase

import com.nsp.dashboard.monitoring.MonitoringFixtures as F
import com.nsp.dashboard.monitoring.domain.*
import com.nsp.dashboard.monitoring.usecase.command.*
import com.nsp.dashboard.monitoring.usecase.authorization.MonitoringAccessPolicy
import com.nsp.dashboard.monitoring.usecase.port.MonitoringRepositoryPort
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.query.GetUserReferenceQuery
import com.nsp.dashboard.organization.usecase.command.CreatePeriodsUseCase
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.shared.domain.ValidationException
import io.mockk.*
import org.junit.jupiter.api.Test
import java.util.UUID
import kotlin.test.*

class MonitoringDistributionHygieneTest {
    @Test fun `copia quantidades e acesso extra sem levar responsavel Meta 05`() {
        val repository = mockk<MonitoringRepositoryPort>()
        val access = mockk<MonitoringAccessPolicy>(relaxed = true)
        val save = mockk<SaveMonitoringDistributionUseCase>()
        val source = MonitoringDistribution(UUID.randomUUID(), "2026-11", F.sectorId, F.user,
            extra = setOf(UUID.randomUUID()), hygieneResponsible = F.user.copy(id = UUID.randomUUID()))
        every { repository.distributions("2026-11") } returns listOf(source)
        every { save.execute(any()) } answers { source.copy(competence = firstArg<SaveMonitoringDistributionInput>().competence, hygieneResponsible = null) }
        val result = CopyMonitoringDistributionUseCase(repository, access, save).execute("2026-12")
        val input = slot<SaveMonitoringDistributionInput>()
        verify { save.execute(capture(input)) }
        assertNull(input.captured.hygieneResponsible)
        assertEquals(source.quotas, input.captured.quotas)
        assertEquals(source.extra, input.captured.extra)
        assertEquals(source.responsible.id, input.captured.collaboratorId)
        assertNull(result.single().hygieneResponsible)
    }
    @Test fun `salva responsavel opcional valido preserva aprovacao e valida colaborador ativo`() {
        val repository = mockk<MonitoringRepositoryPort>(relaxed = true)
        val access = mockk<MonitoringAccessPolicy>(relaxed = true)
        val users = mockk<GetUserReferenceQuery>()
        val periods = mockk<CreatePeriodsUseCase>(relaxed = true)
        val audit = mockk<RegisterAuditEntryUseCase>(relaxed = true)
        val period = com.nsp.dashboard.organization.usecase.port.PeriodReference(UUID.randomUUID(),
            com.nsp.dashboard.organization.usecase.port.SectorReference(F.sectorId, "Unidade Fictícia", true), 11, 2026,
            com.nsp.dashboard.organization.domain.PeriodStatus.OPEN, true)
        val specialist = F.user.copy(id = UUID.randomUUID(), name = "Monitor Fictício")
        val approval = MonitoringApproval(F.at, F.user.id, F.user.name)
        val original = MonitoringDistribution(period.id, "2026-11", F.sectorId, F.user, approved = approval)
        every { access.period("2026-11", F.sectorId, true) } returns period
        every { repository.distribution(period.id) } returns original
        every { users.execute(F.user.id) } returns com.nsp.dashboard.identity.usecase.query.UserReference(F.user.id,F.user.name,F.user.email,Role.COLLABORATOR,true)
        every { users.execute(specialist.id) } returns com.nsp.dashboard.identity.usecase.query.UserReference(specialist.id,specialist.name,specialist.email,Role.COLLABORATOR,true)
        val save = SaveMonitoringDistributionUseCase(repository, access, users, periods, audit)
        val input = SaveMonitoringDistributionInput("2026-11", F.sectorId, F.user.id, original.quotas, emptySet(), hygieneResponsible = specialist.id)
        val saved = save.execute(input)
        assertEquals(specialist, saved.hygieneResponsible)
        assertEquals(approval, saved.approved)
        assertNull(save.execute(input.copy(hygieneResponsible = null)).hygieneResponsible)
        every { users.execute(specialist.id) } returns com.nsp.dashboard.identity.usecase.query.UserReference(specialist.id,specialist.name,specialist.email,Role.COLLABORATOR,false)
        assertFailsWith<ValidationException> { save.execute(input) }
        every { users.execute(specialist.id) } returns com.nsp.dashboard.identity.usecase.query.UserReference(specialist.id,specialist.name,specialist.email,Role.MANAGER,true)
        assertFailsWith<ValidationException> { save.execute(input) }
    }

}
