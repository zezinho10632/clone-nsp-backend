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
import com.nsp.dashboard.identity.usecase.query.GetUserReferenceQuery
import com.nsp.dashboard.identity.usecase.query.UserReference
import com.nsp.dashboard.monitoring.usecase.command.ImportMonitoringWorkbookInput
import com.nsp.dashboard.monitoring.usecase.command.ImportMonitoringWorkbookUseCase
import io.mockk.verify
import java.time.Clock
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 3A muda em 2026-10 (Douglas, 09/11); 3B continua em 2026-11: ensaio da planilha e leitura dos enviados precisam respeitar o mês. Dados fictícios. */
class MonitoringCompetenceProfileTest {
    private val fields = F.fieldsWithNeonatal()
    private val sector = SectorReference(UUID.randomUUID(), "3B", true)
    private val organization = mockk<OrganizationLookupPort>()
    private val repository = mockk<MonitoringRepositoryPort>()

    private fun row(number: Int, vararg cells: ImportCell) = ImportRow(number, cells.toList())
    private fun text(vararg values: String) = values.map(::ImportCell).toTypedArray()

    /** Planilha da 3A/3B com a Meta 02 neonatal (VACINAS) e a aba da Meta 7.1; `date` = data do monitoramento (ou nenhuma). */
    private fun workbook(date: LocalDate?, unit: String = "3B"): List<ImportSheet> = listOf(
        ImportSheet("META 02", listOf(
            row(1, *text("UNIDADE", "REGISTRO", "NOME", "PROFISSIONAIS APRESENTAM-SE AO PACIENTE / ACOMPANHANTE?", "VACINAS", "DATA DO MONITORAMENTO", "RESPONSÁVEL PELO LANÇAMENTO")),
            row(2, *text(unit, "12345", "Pessoa Ficticia", "SIM", "SIM"), ImportCell(date?.toString().orEmpty(), date), ImportCell("Colaboradora Ficticia")),
        )),
        ImportSheet("AVALIAÇÃO DE CUIDADOS ESPECIFICOS", listOf(
            row(1, *text("NOME", "DATA DE ADMISSÃO", "UNIDADE", "REGISTRO", "EDEMAS")),
            row(2, *text("Pessoa Ficticia", "", unit, "12345", "SIM")),
        )),
    )

    private fun preview(sheets: List<ImportSheet>, fileName: String = "planilha.xlsx", sectorName: String = "3B"): com.nsp.dashboard.monitoring.usecase.query.MonitoringImportPreview {
        val reader = mockk<MonitoringWorkbookReaderPort>()
        val aliases = mockk<MonitoringSectorAliasPort>()
        every { reader.read(any()) } returns sheets
        every { repository.fields() } returns fields
        every { repository.distributions(any()) } returns emptyList()
        every { aliases.aliases() } returns emptyMap()
        every { organization.listSectors() } returns listOf(sector.copy(name = sectorName))
        every { repository.sectorRules() } returns legacySectorRules(sector.id to sectorName)
        return PreviewMonitoringImportQuery(mockk<MonitoringAccessPolicy>(relaxed = true), reader, repository, aliases, organization, mockk(relaxed = true)).execute(ByteArray(0), fileName)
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

    @Test fun `ensaio da 3A em outubro usa neonatal pelas datas ou nome do arquivo`() {
        for ((date, fileName) in listOf(LocalDate.of(2026, 10, 20) to "planilha.xlsx", null to "3A OUTUBRO 2026.xlsx")) {
            val result = preview(workbook(date, "3A"), fileName, "3A")
            assertEquals("2026-10", result.competence)
            assertTrue(result.issues.none { it.message.startsWith(careOnlyNeonatal) }, result.issues.toString())
        }
    }

    @Test fun `carga e ensaio da carga da 3A em outubro preservam respostas neonatais`() = load3A("3A")

    @Test fun `carga e ensaio resolvem ENFERMARIA 3A antes de escolher perfil`() = load3A("ENFERMARIA 3A")

    @Test fun `previa resolve ENFERMARIA 3A pelo cadastro inclusive sem alias salvo`() {
        for ((date, fileName) in listOf(LocalDate.of(2026, 10, 20) to "planilha.xlsx", null to "OUTUBRO 2026.xlsx")) {
            val result = preview(workbook(date, "ENFERMARIA 3A"), fileName, "3A")
            assertEquals(sector.id, result.units.single().sectorId)
            assertTrue(result.issues.isEmpty(), result.issues.toString())
        }
        val before = preview(workbook(LocalDate.of(2026, 9, 20), "ENFERMARIA 3A"), sectorName = "3A")
        assertTrue(before.issues.any { it.message.startsWith(careOnlyNeonatal) })
    }

    private fun load3A(source: String) {
        val sector3A = sector.copy(name = "3A")
        val period = PeriodReference(UUID.randomUUID(), sector3A, 10, 2026, PeriodStatus.OPEN, true)
        val reader = mockk<MonitoringWorkbookReaderPort>()
        val access = mockk<MonitoringAccessPolicy>(relaxed = true)
        val repo = mockk<MonitoringRepositoryPort>(relaxed = true)
        every { repo.sectorRules() } returns legacySectorRules(sector3A.id to sector3A.name)
        val users = mockk<GetUserReferenceQuery>()
        val extra = if (source == "ENFERMARIA 3A") listOf(ImportSheet("META 06", listOf(
            row(1, *text("UNIDADE", "REGISTRO", "NOME", "ESCALA ADMISSÃO MEOWS", "ESCALA DIARIA MEOWS", "Recebeu o folder de orientação de queda?")),
            row(2, *text(source, "12345", "Pessoa Ficticia", "PONTUAÇÃO 2", "SIM", "NÃO SE APLICA")),
            row(3, *text(source, "#ERRO", "", "", "SIM")),
        ))) else emptyList()
        every { reader.read(any()) } returns workbook(LocalDate.of(2026, 10, 20), source) + extra
        every { repo.fields() } returns fields
        every { repo.entry(any()) } returns null
        every { repo.distribution(period.id) } returns MonitoringDistribution(period.id, "2026-10", sector3A.id, F.user)
        every { organization.resolveSector(sector3A.id) } returns sector3A
        every { organization.listPeriods(sector3A.id, 2026) } returns listOf(period)
        every { access.period("2026-10", sector3A.id, any()) } returns period
        every { access.user() } returns F.user
        every { users.execute(F.user.id) } returns UserReference(F.user.id, F.user.name, F.user.email, Role.COLLABORATOR, true)
        val importer = ImportMonitoringWorkbookUseCase(access, reader, repo, mockk(relaxed = true), organization, users,
            mockk(relaxed = true), mockk(relaxed = true), Clock.fixed(F.at, java.time.ZoneOffset.UTC), mockk(relaxed = true), mockk(relaxed = true))
        val input = ImportMonitoringWorkbookInput(ByteArray(0), "planilha.xlsx", "2026-10", F.user.id, mapOf(source to sector3A.id), null)
        val dry = importer.execute(input.copy(dryRun = true))
        assertEquals(1, dry.created)
        if (extra.isEmpty()) assertTrue(dry.issues.isEmpty(), dry.issues.toString())
        else {
            assertEquals(2, dry.issues.size)
            assertTrue(dry.issues.none { it.blocking })
            assertTrue(dry.issues.any { it.message == "Linha sem número de registro do paciente; não entrou" })
            assertTrue(dry.issues.any { it.message == "1 respostas NÃO SE APLICA em perguntas só SIM/NÃO ficaram em branco" })
        }
        verify(exactly = 0) { repo.saveEntry(any()) }
        val saved = importer.execute(input)
        assertEquals(dry, saved.copy(batchId = null))
        verify(exactly = 1) { repo.saveEntry(match {
            it.data.competence == "2026-10" && it.data.sectorId == sector3A.id &&
                it.data.answers["02"] == mapOf("apresentam" to "SIM", "vacinas" to "SIM") &&
                it.data.answers["71"] == mapOf("edemas" to "SIM") &&
                (extra.isEmpty() || it.data.answers["06"] == mapOf("mews_adm" to "PONTUAÇÃO 2", "mews_dia" to "SIM"))
        }) }
    }

    @Test fun `leitura dos enviados calcula a Meta 02 da 3A pela competencia de cada envio`() {
        val september = PeriodReference(UUID.randomUUID(), SectorReference(UUID.randomUUID(), "3A", true), 9, 2026, PeriodStatus.OPEN, true)
        val october = september.copy(id = UUID.randomUUID(), month = 10)
        val november = september.copy(id = UUID.randomUUID(), month = 11)
        fun entry(period: PeriodReference, competence: String, answers: Map<String, String>) = MonitoringEntry(UUID.randomUUID(), period.id,
            MonitoringEntryData("patient", competence, period.sector.id, "Paciente Fictício Gama", "FIC-31031", answers = mapOf("02" to answers)), F.user, F.at, F.user, F.at, fieldsVersion = fields.version)
        // Douglas, 09/11/2026: outubro da 3A agora é neonatal; setembro conserva o padrão.
        // `boletim` só vale na Meta 02 padrão; `vacinas`, só na neonatal: cada mês só calcula com as perguntas do seu perfil.
        val entries = listOf(entry(september, "2026-09", mapOf("boletim" to "SIM")), entry(october, "2026-10", mapOf("vacinas" to "SIM")), entry(november, "2026-11", mapOf("vacinas" to "SIM")))
        fun sent(period: PeriodReference, competence: String) = MonitoringDistribution(period.id, competence, period.sector.id, F.user, approved = MonitoringApproval(F.at, F.user.id, F.user.name))
        every { repository.entries(any()) } returns entries
        every { repository.choices(any()) } returns emptyMap()
        every { repository.fields() } returns fields
        every { repository.distributions(any()) } answers { when (firstArg<String>()) {
            "2026-09" -> listOf(sent(september, "2026-09")); "2026-10" -> listOf(sent(october, "2026-10")); "2026-11" -> listOf(sent(november, "2026-11")); else -> emptyList() } }
        every { organization.listPeriods(any()) } returns listOf(september, october, november)
        every { repository.sectorRules() } returns legacySectorRules(september.sector.id to september.sector.name)
        val current = mockk<CurrentUserProvider>()
        every { current.require() } returns AuthenticatedUser(F.user.id, F.user.email, F.user.name, Role.ADMIN, setOf("XRAY_MANAGE"))

        val byCompetence = ReadSentMonitoringComplianceQuery(repository, organization, current).execute(2026).associateBy { it.competence }
        assertEquals(setOf("2026-09", "2026-10", "2026-11"), byCompetence.keys)
        assertEquals(100.0, byCompetence.getValue("2026-09").compliance["patientCommunication"])
        assertEquals(100.0, byCompetence.getValue("2026-10").compliance["patientCommunication"])
        assertEquals(100.0, byCompetence.getValue("2026-11").compliance["patientCommunication"])
    }
}
