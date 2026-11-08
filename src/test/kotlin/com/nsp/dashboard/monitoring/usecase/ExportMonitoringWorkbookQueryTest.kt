package com.nsp.dashboard.monitoring.usecase

import com.nsp.dashboard.monitoring.MonitoringFixtures as F
import com.nsp.dashboard.monitoring.domain.*
import com.nsp.dashboard.monitoring.usecase.authorization.MonitoringAccessPolicy
import com.nsp.dashboard.monitoring.usecase.port.MonitoringRepositoryPort
import com.nsp.dashboard.monitoring.usecase.query.*
import com.nsp.dashboard.organization.usecase.port.SectorReference
import io.mockk.*
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.*

class ExportMonitoringWorkbookQueryTest {
    private val repository = mockk<MonitoringRepositoryPort>()
    private val snapshot = mockk<ReadMonitoringSnapshotQuery>()
    private val access = mockk<MonitoringAccessPolicy>()
    private val fields = F.fields()
    private val query = ExportMonitoringWorkbookQuery(snapshot, repository, access, Clock.fixed(F.at, ZoneOffset.UTC))
    private val period = UUID.randomUUID()
    // LGPD: a consulta recebe o estado persistido já convertido pela gravação/V20.
    private fun entry(data: MonitoringEntryData = F.patient(), deleted: Boolean = false, version: Long = 1) =
        MonitoringEntry(UUID.randomUUID(), period, data.copy(name = data.name?.let(com.nsp.dashboard.shared.domain.PatientInitials::of)), F.user, F.at, F.user, F.at, deleted, version)
    private fun unit(id: UUID = period, sent: MonitoringSent? = null) = MonitoringUnitView(
        MonitoringDistribution(id, "2026-10", F.sectorId, F.user, sent = sent),
        SectorReference(F.sectorId, "Unidade Fictícia $id", true), false,
        MonitoringCalculations.progress(emptyList(), fields, MonitoringMetas.defaultQuotas, "Unidade Fictícia $id", "2026-10"), 0,
        MonitoringCalculations.calculate(emptyList(), fields),
    )
    private fun prepare(entries: List<MonitoringEntry>, units: List<MonitoringUnitView> = listOf(unit()),
                        current: MonitoringFields = fields, versions: Map<Long, MonitoringFields> = emptyMap(), fixes: List<MonitoringFix> = emptyList()) {
        every { access.require("PANEL_VIEW") } just Runs
        every { access.user() } returns F.user
        every { repository.fieldVersions(any()) } returns versions
        val projected = units.map { unit ->
            val active = entries.filter { it.periodId == unit.distribution.periodId && !it.deleted }.map { it.data }
            unit.copy(progress = MonitoringCalculations.progress(active, current, unit.distribution.quotas, unit.sector.name, "2026-10"),
                calculation = MonitoringCalculations.calculate(active, current))
        }
        every { snapshot.execute("2026-10", null) } returns MonitoringSnapshot(projected, entries, fixes, current)
    }

    @Test fun `uniao conserva pergunta desativada chave removida e rotulo da versao de cada entrada`() {
        val old = fields.copy(metas = fields.metas + ("01" to (fields.metas.getValue("01") + MonitoringQuestion("antiga", "Pergunta histórica", "text"))))
        val current = fields.copy(version = 2, metas = fields.metas + ("01" to fields.metas.getValue("01").map {
            if (it.key == "pulseira") it.copy(text = "Pulseira atual", active = false) else it
        }))
        val historical = entry(F.patient(mapOf("01" to mapOf("pulseira" to "SIM", "antiga" to "Texto preservado"))))
        val recent = entry(F.patient(mapOf("01" to mapOf("pulseira" to "NÃO"))), version = 2)
        prepare(listOf(historical, recent), current = current, versions = mapOf(1L to old, 2L to current))
        val sheet = query.execute("2026-10").sheets[1]
        val labels = sheet.columns.map { it.label }
        val oldIndex = labels.indexOf("Pulseira [pulseira]")
        val currentIndex = labels.indexOf("Pulseira atual [pulseira]")
        assertTrue(oldIndex >= 0 && currentIndex >= 0)
        assertEquals("SIM", sheet.rows[0][oldIndex]); assertNull(sheet.rows[0][currentIndex])
        assertEquals("NÃO", sheet.rows[1][currentIndex]); assertNull(sheet.rows[1][oldIndex])
        assertEquals("Texto preservado", sheet.rows[0][labels.indexOf("Pergunta histórica")])
        assertEquals("PFA", sheet.rows[0][2]); assertEquals("FIC-17017", sheet.rows[0][3])
    }

    @Test fun `versao ausente usa rotulos atuais e chave desconhecida permanece exportavel`() {
        prepare(listOf(entry(F.patient(mapOf("01" to mapOf("pulseira" to "SIM", "legado" to "Valor fictício"))), version = 99)))
        val sheet = query.execute("2026-10").sheets[1]
        val labels = sheet.columns.map { it.label }
        assertEquals("SIM", sheet.rows.single()[labels.indexOf("Pulseira")])
        assertEquals("Valor fictício", sheet.rows.single()[labels.indexOf("legado")])
    }

    @Test fun `excluidos nao entram nos dados nem totais mas exclusoes aparecem nas correcoes`() {
        val deleted = entry(deleted = true)
        val fix = MonitoringFix(UUID.randomUUID(), deleted.id, F.sectorId, "Unidade Fictícia", "2026-10", "PFA",
            "deleted", "Lançamento excluído", "false", "true", "Registro fictício duplicado", false, F.user.id, F.user.name, F.user.email, F.at)
        prepare(listOf(deleted), fixes = listOf(fix))
        val workbook = query.execute("2026-10")
        assertEquals(0, workbook.patientCount)
        assertTrue(workbook.sheets.drop(1).dropLast(1).all { it.rows.isEmpty() })
        assertEquals("Não iniciada", workbook.sheets[0].rows[0][2])
        assertEquals(0, workbook.sheets[0].rows.last()[3])
        assertEquals("Lançamento excluído", workbook.sheets.last().rows.single()[3])
    }

    @Test fun `resumo inclui enviada em andamento e nao iniciada e calcula total como painel`() {
        val patient = entry(F.patient(mapOf("01" to mapOf("pulseira" to "SIM"))))
        val sent = unit(UUID.randomUUID(), MonitoringSent(F.at, F.user.id, F.user.name, 0, 95))
        prepare(listOf(patient), listOf(sent, unit(), unit(UUID.randomUUID())))
        val workbook = query.execute("2026-10")
        val rows = workbook.sheets.first().rows
        assertEquals("Enviada em 17/10/2026 09:00 por ${F.user.name}", rows[0][2])
        assertEquals("Em andamento", rows[1][2]); assertEquals("Não iniciada", rows[2][2])
        assertEquals("Total do hospital", rows.last()[0]); assertEquals(1, rows.last()[3])
        assertEquals(1.0, rows.last()[5])
        assertEquals(3, workbook.unitCount)
        assertEquals(9, workbook.generatedAt.hour)
        assertTrue(workbook.sheets.first().heading[1].contains("09:00 por ${F.user.name}"))
    }

    @Test fun `sem distribuicao retorna resumo explicativo e todas as abas vazias`() {
        prepare(emptyList(), emptyList())
        val workbook = query.execute("2026-10")
        assertEquals(8, workbook.sheets.size)
        assertTrue(workbook.sheets.first().heading.contains("Nenhuma unidade distribuída"))
        assertEquals("Total do hospital", workbook.sheets.first().rows.single()[0])
        assertTrue(workbook.sheets.drop(1).all { it.rows.isEmpty() })
    }

    @Test fun `higiene preserva os cinco momentos e conformidade calculada`() {
        val observation = F.hygiene(mapOf("antes_contato" to "HIGIENIZOU COM ÁLCOOL GEL", "apos_contato" to "NÃO HIGIENIZOU"))
        prepare(listOf(entry(observation)))
        val workbook = query.execute("2026-10")
        val sheet = workbook.sheets[6]
        assertEquals(1, workbook.hygieneCount)
        assertEquals(MonitoringMetas.moments.map { MonitoringMetas.momentLabels.getValue(it) }, sheet.columns.subList(6, 11).map { it.label })
        assertEquals(0.5, sheet.rows.single()[11])
        assertEquals("HIGIENIZOU COM ÁLCOOL GEL", sheet.rows.single()[6])
        assertEquals("NÃO HIGIENIZOU", sheet.rows.single()[9])
    }
}

class ExportMonitoringFixScopeTest {
    @org.junit.jupiter.api.Test fun `correcao mostra a meta e nao o campo interno`() {
        org.junit.jupiter.api.Assertions.assertEquals("Meta 01 · Identificação", ExportMonitoringWorkbookQuery.fixScope("answers.01.pulseira"))
        org.junit.jupiter.api.Assertions.assertEquals("Meta 07 · Lesão por pressão", ExportMonitoringWorkbookQuery.fixScope("notApplicable.07"))
        org.junit.jupiter.api.Assertions.assertEquals("Lançamento", ExportMonitoringWorkbookQuery.fixScope("deleted"))
        org.junit.jupiter.api.Assertions.assertEquals("Meta 05 · Higiene das mãos", ExportMonitoringWorkbookQuery.fixScope("moments.antes_contato"))
        org.junit.jupiter.api.Assertions.assertEquals("Dados do paciente", ExportMonitoringWorkbookQuery.fixScope("record"))
    }
}
