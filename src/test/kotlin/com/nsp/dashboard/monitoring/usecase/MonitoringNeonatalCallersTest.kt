package com.nsp.dashboard.monitoring.usecase

import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.authorization.AuthenticatedUser
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.indicators.usecase.command.WriteMonitoringIndicatorsInput
import com.nsp.dashboard.indicators.usecase.command.WriteMonitoringIndicatorsUseCase
import com.nsp.dashboard.monitoring.MonitoringFixtures as F
import com.nsp.dashboard.monitoring.domain.*
import com.nsp.dashboard.monitoring.usecase.authorization.MonitoringAccessPolicy
import com.nsp.dashboard.monitoring.usecase.command.*
import com.nsp.dashboard.monitoring.usecase.port.MonitoringRepositoryPort
import com.nsp.dashboard.monitoring.usecase.query.*
import com.nsp.dashboard.shared.domain.ValidationException
import com.nsp.dashboard.organization.domain.PeriodStatus
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import com.nsp.dashboard.organization.usecase.port.PeriodReference
import com.nsp.dashboard.organization.usecase.port.SectorReference
import io.mockk.*
import org.junit.jupiter.api.Test
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Quem calcula o indicador (aprovação/publicação e leitura dos enviados) usa as perguntas do perfil da unidade. Dados fictícios. */
class MonitoringNeonatalCallersTest {
    private val fields = F.fieldsWithNeonatal()
    private val sector = SectorReference(UUID.randomUUID(), "UTI NEONATAL", true)
    private val period = PeriodReference(UUID.randomUUID(), sector, 10, 2026, PeriodStatus.OPEN, true)
    // `vacinas` só existe na Meta 02 neonatal: com o perfil padrão a meta ficaria sem percentual.
    private val entry = MonitoringEntry(UUID.randomUUID(), period.id, MonitoringEntryData("patient", "2026-10", sector.id, "Paciente Fictício Beta", "FIC-71071",
        answers = mapOf("02" to mapOf("vacinas" to "SIM"))), F.user, F.at, F.user, F.at, fieldsVersion = fields.version)
    private val unit = MonitoringDistribution(period.id, "2026-10", sector.id, F.user, approved = MonitoringApproval(F.at, F.user.id, F.user.name))
    private val repository = mockk<MonitoringRepositoryPort>()
    private val organization = mockk<OrganizationLookupPort>()

    init {
        every { repository.entries(any()) } returns listOf(entry)
        every { repository.choices(any()) } returns emptyMap()
        every { repository.fields(any()) } returns fields
        every { repository.sectorRules() } returns legacySectorRules(sector.id to sector.name)
        every { repository.distributions(any()) } answers { if (firstArg<String>() == "2026-10") listOf(unit) else emptyList() }
        every { organization.resolveSector(sector.id) } returns sector
        every { organization.listPeriods(any()) } returns listOf(period)
    }

    @Test fun `publicacao na aprovacao usa a Meta 02 neonatal`() {
        val indicators = mockk<WriteMonitoringIndicatorsUseCase>(relaxed = true)
        val written = slot<WriteMonitoringIndicatorsInput>()
        every { indicators.execute(capture(written)) } returns mockk(relaxed = true)
        PublishMonitoringIndicatorsUseCase(repository, indicators, organization).execute(unit)
        assertEquals(100.0, written.captured.complianceIndicator["patientCommunication"])
    }

    @Test fun `leitura dos enviados usa a Meta 02 neonatal`() {
        val current = mockk<CurrentUserProvider>()
        every { current.require() } returns AuthenticatedUser(F.user.id, F.user.email, F.user.name, Role.ADMIN, setOf("XRAY_MANAGE"))
        val sent = ReadSentMonitoringComplianceQuery(repository, organization, current).execute(2026).single()
        assertEquals(100.0, sent.compliance["patientCommunication"])
    }
}
