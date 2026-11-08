package com.nsp.dashboard.monitoring.usecase

import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.authorization.AuthenticatedUser
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.monitoring.MonitoringFixtures as F
import com.nsp.dashboard.monitoring.domain.*
import com.nsp.dashboard.monitoring.usecase.authorization.MonitoringAccessPolicy
import com.nsp.dashboard.monitoring.usecase.port.MonitoringRepositoryPort
import com.nsp.dashboard.monitoring.usecase.port.MonitoringSectorAliasPort
import com.nsp.dashboard.monitoring.usecase.port.MonitoringWorkbookReaderPort
import com.nsp.dashboard.monitoring.usecase.query.PreviewMonitoringImportQuery
import com.nsp.dashboard.monitoring.usecase.query.ReadSentMonitoringComplianceQuery
import com.nsp.dashboard.organization.domain.PeriodStatus
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import com.nsp.dashboard.organization.usecase.port.PeriodReference
import com.nsp.dashboard.organization.usecase.port.SectorReference
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 3A/3B mudam de perfil na competência 2026-11: ensaio da planilha e leitura dos enviados precisam respeitar o mês. Dados fictícios. */
class MonitoringCompetenceProfileTest {
    private val fields = F.fieldsWithNeonatal()
    private val sector = SectorReference(UUID.randomUUID(), "3B", true)
    private val organization = mockk<OrganizationLookupPort>()
    private val repository = mockk<MonitoringRepositoryPort>()

    private fun row(number: Int, vararg cells: ImportCell) = ImportRow(number, cells.toList())
    private fun text(vararg values: String) = values.map(::ImportCell).toTypedArray()

    /** Planilha da 3B com a Meta 02 neonatal (VACINAS) e a aba da Meta 7.1; `date` = data do monitoramento (ou nenhuma). */
    private fun workbook(date: LocalDate?): List<ImportSheet> = listOf(
        ImportSheet("META 02", listOf(
            row(1, *text("UNIDADE", "REGISTRO", "NOME", "PROFISSIONAIS APRESENTAM-SE AO PACIENTE / ACOMPANHANTE?", "VACINAS", "DATA DO MONITORAMENTO", "RESPONSÁVEL PELO LANÇAMENTO")),
            row(2, *text("3B", "12345", "Pessoa Ficticia", "SIM", "SIM"), ImportCell(date?.toString().orEmpty(), date), ImportCell("Colaboradora Ficticia")),
        )),
        ImportSheet("AVALIAÇÃO DE CUIDADOS ESPECIFICOS", listOf(
            row(1, *text("NOME", "DATA DE ADMISSÃO", "UNIDADE", "REGISTRO", "EDEMAS")),
            row(2, *text("Pessoa Ficticia", "", "3B", "12345", "SIM")),
        )),
    )

    private fun preview(sheets: List<ImportSheet>, fileName: String = "planilha.xlsx"): com.nsp.dashboard.monitoring.usecase.query.MonitoringImportPreview {
        val reader = mockk<MonitoringWorkbookReaderPort>()
        val aliases = mockk<MonitoringSectorAliasPort>()
        every { reader.read(any()) } returns sheets
        every { repository.fields() } returns fields
        every { repository.distributions(any()) } returns emptyList()
        every { aliases.aliases() } returns emptyMap()
        every { organization.listSectors() } returns listOf(sector)
        return PreviewMonitoringImportQuery(mockk<MonitoringAccessPolicy>(relaxed = true), reader, repository, aliases, organization).execute(ByteArray(0), fileName)
    }

    // A prévia não mostra as respostas, e as colunas da Meta 02/PEWS são reconhecidas pelos dois perfis; o que ela expõe por perfil
    // é o aviso de que a Meta 7.1 só vale em unidade neonatal.
    private val careOnlyNeonatal = "Meta 7.1 é só das unidades neonatais"

    @Test fun `ensaio da 3B com datas de 2026-10 usa o perfil padrao`() {
        val result = preview(workbook(LocalDate.of(2026, 10, 20)))
        assertEquals("2026-10", result.competence)
        assertTrue(result.issues.any { it.message.startsWith(careOnlyNeonatal) }, result.issues.toString())
    }

    @Test fun `ensaio da 3B com datas de 2026-11 usa o perfil neonatal`() {
        val result = preview(workbook(LocalDate.of(2026, 11, 3)))
        assertEquals("2026-11", result.competence)
        assertTrue(result.issues.none { it.message.startsWith(careOnlyNeonatal) }, result.issues.toString())
    }

    @Test fun `ensaio da 3B sem mes descoberto usa o perfil padrao`() {
        val result = preview(workbook(null))
        assertNull(result.competence)
        assertTrue(result.issues.any { it.message.startsWith(careOnlyNeonatal) }, result.issues.toString())
    }

    @Test fun `leitura dos enviados calcula a Meta 02 da 3A pela competencia de cada envio`() {
        val october = PeriodReference(UUID.randomUUID(), SectorReference(UUID.randomUUID(), "3A", true), 10, 2026, PeriodStatus.OPEN, true)
        val november = october.copy(id = UUID.randomUUID(), month = 11)
        fun entry(period: PeriodReference, competence: String, answers: Map<String, String>) = MonitoringEntry(UUID.randomUUID(), period.id,
            MonitoringEntryData("patient", competence, period.sector.id, "Paciente Fictício Gama", "FIC-31031", answers = mapOf("02" to answers)), F.user, F.at, F.user, F.at, fieldsVersion = fields.version)
        // `boletim` só vale na Meta 02 padrão; `vacinas`, só na neonatal: cada mês só calcula com as perguntas do seu perfil.
        val entries = listOf(entry(october, "2026-10", mapOf("boletim" to "SIM")), entry(november, "2026-11", mapOf("vacinas" to "SIM")))
        fun sent(period: PeriodReference, competence: String) = MonitoringDistribution(period.id, competence, period.sector.id, F.user, approved = MonitoringApproval(F.at, F.user.id, F.user.name))
        every { repository.entries(any()) } returns entries
        every { repository.choices(any()) } returns emptyMap()
        every { repository.fields() } returns fields
        every { repository.distributions(any()) } answers { when (firstArg<String>()) {
            "2026-10" -> listOf(sent(october, "2026-10")); "2026-11" -> listOf(sent(november, "2026-11")); else -> emptyList() } }
        every { organization.listPeriods(any()) } returns listOf(october, november)
        val current = mockk<CurrentUserProvider>()
        every { current.require() } returns AuthenticatedUser(F.user.id, F.user.email, F.user.name, Role.ADMIN, setOf("XRAY_MANAGE"))

        val byCompetence = ReadSentMonitoringComplianceQuery(repository, organization, current).execute(2026).associateBy { it.competence }
        assertEquals(setOf("2026-10", "2026-11"), byCompetence.keys)
        assertEquals(100.0, byCompetence.getValue("2026-10").compliance["patientCommunication"])
        assertEquals(100.0, byCompetence.getValue("2026-11").compliance["patientCommunication"])
    }
}
