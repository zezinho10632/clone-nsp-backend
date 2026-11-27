package com.nsp.dashboard.monitoring.usecase

import com.nsp.dashboard.monitoring.MonitoringFixtures as F
import com.nsp.dashboard.monitoring.domain.*
import com.nsp.dashboard.monitoring.usecase.authorization.MonitoringAccessPolicy
import com.nsp.dashboard.monitoring.usecase.command.*
import com.nsp.dashboard.monitoring.usecase.port.MonitoringRepositoryPort
import com.nsp.dashboard.monitoring.usecase.query.*
import com.nsp.dashboard.organization.domain.PeriodStatus
import com.nsp.dashboard.organization.usecase.port.PeriodReference
import com.nsp.dashboard.organization.usecase.port.SectorReference
import com.nsp.dashboard.shared.domain.ValidationException
import io.mockk.*
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * Progresso com o perfil da unidade em todos os chamadores, e escolha de pergunta por perfil. Dados fictícios.
 * Os três primeiros testes verificam que a Meta 02 neonatal fecha no envio, no painel e na exportação; eles passam mesmo sem `forSector`,
 * porque pela regra de 03/11 paciente gravado já conclui a meta (as respostas não importam). Quem prova que `progress` lê o perfil da unidade
 * é o teste "progresso segue o perfil da unidade - meta ausente no neonatal nao conta".
 */
class MonitoringNeonatalProgressTest {
    private val fields = F.fieldsWithNeonatal()
    private val clock = Clock.fixed(F.at, ZoneOffset.UTC)
    private val sector = SectorReference(UUID.randomUUID(), "UTI NEONATAL", true)
    private val standardSector = SectorReference(UUID.randomUUID(), "Unidade Fictícia", true)
    private val period = PeriodReference(UUID.randomUUID(), sector, 10, 2026, PeriodStatus.OPEN, true)
    private val standardPeriod = PeriodReference(UUID.randomUUID(), standardSector, 10, 2026, PeriodStatus.OPEN, true)
    private val unit = MonitoringDistribution(period.id, "2026-10", sector.id, F.user)
    // Pacientes respondendo só as perguntas novas da Meta 02 (nada das antigas).
    private fun patient() = MonitoringEntryData("patient", "2026-10", sector.id, "Paciente Fictício Beta", "FIC-71071",
        answers = mapOf("02" to mapOf("vacinas" to "SIM", "preparo_alta" to "NÃO")))
    private fun record(deleted: Boolean = false) = MonitoringEntry(UUID.randomUUID(), period.id, patient(), F.user, F.at, F.user, F.at, deleted, fields.version)
    private val entries = List(3) { record() }
    private val repository = mockk<MonitoringRepositoryPort>()
    private val access = mockk<MonitoringAccessPolicy>()

    init {
        every { repository.entries(any()) } returns entries
        every { repository.choices(any()) } returns emptyMap()
        every { repository.fields(any()) } returns fields
        every { repository.sectorRules() } returns legacySectorRules(sector.id to sector.name, standardSector.id to standardSector.name)
        every { repository.fixes(any()) } returns emptyList()
        every { repository.distributions("2026-10") } returns listOf(unit)
        every { repository.saveDistribution(any()) } just Runs
        every { access.require(any()) } just Runs
        every { access.requireEntryRead() } just Runs
        every { access.visible(any()) } returns true
        every { access.hygieneOnly(any()) } returns false
        every { access.requireUnitSend(any()) } just Runs
        every { access.unit("2026-10", sector.id, any()) } returns unit
        every { access.period("2026-10", sector.id, any()) } returns period
        every { access.user() } returns F.user
    }

    @Test fun `envio conclui a Meta 02 da unidade neonatal e a 7_1 nunca entra`() {
        val result = SendMonitoringUnitUseCase(repository, access, clock).execute("2026-10", sector.id)
        assertEquals(3, result.progress.metas.getValue("02").done)
        assertEquals(MonitoringMetas.all, result.progress.metas.keys.toList())
    }

    @Test fun `snapshot e painel contam a Meta 02 neonatal como completa`() {
        val view = ReadMonitoringSnapshotQuery(repository, access).execute("2026-10").units.single()
        assertEquals(3, view.progress.metas.getValue("02").done)
    }

    @Test fun `exportacao conta a Meta 02 neonatal como completa ao recalcular sem os excluidos`() {
        val stale = MonitoringUnitView(unit, sector, false, MonitoringCalculations.progress(emptyList(), fields, unit.quotas, sector.name, "2026-10"), 0, MonitoringCalculations.calculate(emptyList(), fields))
        val snapshot = mockk<ReadMonitoringSnapshotQuery>()
        every { snapshot.execute("2026-10", null) } returns MonitoringSnapshot(listOf(stale), entries + record(deleted = true), emptyList(), fields)
        every { repository.fieldVersions(any()) } returns emptyMap()
        val export = ExportMonitoringWorkbookQuery(snapshot, repository, access, clock)
        // Coluna 6 do Resumo: "Meta 02 · Lançados / exigidos".
        assertEquals("3 / ${unit.quotas.getValue("02")}", export.execute("2026-10").sheets.first().rows.first()[6])
    }

    @Test fun `progresso segue o perfil da unidade - meta ausente no neonatal nao conta`() {
        // Única diferença observável do perfil em `progress` (metaDone: meta in config.metas). Falha se o progresso ignorar `forSector`.
        val withoutMeta03 = fields.copy(neonatal = fields.neonatal - "03")
        val data = entries.map { it.data }
        val neonatal = MonitoringCalculations.progress(data, withoutMeta03, unit.quotas, sector.name, "2026-10")
        val standard = MonitoringCalculations.progress(data, withoutMeta03, unit.quotas, standardSector.name, "2026-10")
        assertEquals(0, neonatal.metas.getValue("03").done)
        assertEquals(3, neonatal.metas.getValue("02").done)
        assertEquals(3, standard.metas.getValue("03").done)
    }

    @Test fun `escolha da pergunta vacinas vale na unidade neonatal e e recusada na padrao`() {
        val choose = ChooseMonitoringIndicatorUseCase(repository, access, mockk(relaxed = true), clock)
        every { access.requireAny(any(), any()) } just Runs
        val saved = slot<MonitoringIndicatorChoice>()
        every { repository.saveChoice(capture(saved)) } just Runs
        choose.execute("2026-10", sector.id, "02", "vacinas")
        assertEquals("vacinas", saved.captured.questionKey)
        every { access.unit("2026-10", standardSector.id, any()) } returns MonitoringDistribution(standardPeriod.id, "2026-10", standardSector.id, F.user)
        every { access.period("2026-10", standardSector.id, any()) } returns standardPeriod
        assertFailsWith<ValidationException> { choose.execute("2026-10", standardSector.id, "02", "vacinas") }
    }
}
