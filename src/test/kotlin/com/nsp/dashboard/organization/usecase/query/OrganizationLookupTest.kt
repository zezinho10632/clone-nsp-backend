package com.nsp.dashboard.organization.usecase.query

import com.nsp.dashboard.organization.domain.*
import com.nsp.dashboard.organization.usecase.port.*
import com.nsp.dashboard.shared.domain.NotFoundException
import io.mockk.*
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.UUID
import kotlin.test.*

class OrganizationLookupTest {
    private val sectors = mockk<SectorRepositoryPort>()
    private val periods = mockk<PeriodRepositoryPort>()
    private val classifications = mockk<ClassificationRepositoryPort>()
    private val categories = mockk<ProfessionalCategoryRepositoryPort>()
    private val query = OrganizationLookupFacade(sectors, periods, classifications, categories)
    private val now = Instant.parse("2030-01-01T00:00:00Z")

    @Test fun `resolver periodo devolve snapshot com setor e status`() {
        val s = Sector.create("Setor Fictício", now, null)
        val p = Period.create(s.id, 2, 2030, now)
        every { sectors.findById(s.id) } returns s
        every { periods.findById(p.id) } returns p
        val snapshot = query.resolvePeriod(p.id)
        p.changeStatus(PeriodStatus.CLOSED, now.plusSeconds(1)); s.rename("Nome Alterado", now.plusSeconds(1))
        assertEquals(PeriodStatus.OPEN, snapshot.status)
        assertEquals("Setor Fictício", snapshot.sector.name)
        assertEquals(2, snapshot.month); assertEquals(2030, snapshot.year)
    }
    @Test fun `consultas ausentes conservam erros proprios`() {
        val id = UUID.randomUUID()
        every { periods.findById(id) } returns null
        every { sectors.findById(id) } returns null
        every { sectors.findByName("Ausente") } returns null
        every { classifications.findById(id) } returns null
        every { categories.findById(id) } returns null
        assertEquals("PERIOD_NOT_FOUND", assertFailsWith<NotFoundException> { query.resolvePeriod(id) }.code)
        assertFailsWith<NotFoundException> { query.resolveSector(id) }
        assertFailsWith<NotFoundException> { query.resolveSector("Ausente") }
        assertFailsWith<NotFoundException> { query.resolveClassification(id) }
        assertFailsWith<NotFoundException> { query.resolveProfessionalCategory(id) }
        assertFailsWith<NotFoundException> { query.listPeriods(id, 2030) }
    }
    @Test fun `listar resolve setor nome e catalogos preservando active`() {
        val s = Sector.create("Setor Fictício", now, null)
        val c = Classification.create("Classificação Fictícia", now)
        val p = ProfessionalCategory.create("Categoria Fictícia", now)
        c.changeActive(false, now)
        every { sectors.listAll() } returns listOf(s)
        every { sectors.findByName(s.name) } returns s
        every { sectors.findById(s.id) } returns s
        every { periods.findBySectorAndYear(s.id, 2030) } returns emptyList()
        every { classifications.findById(c.id) } returns c
        every { categories.findById(p.id) } returns p
        assertEquals(s.id, query.resolveSector(s.name).id)
        assertEquals(listOf(s.id), query.listSectors().map { it.id })
        assertTrue(query.listPeriods(s.id, 2030).isEmpty())
        assertFalse(query.resolveClassification(c.id).active)
        assertTrue(query.resolveProfessionalCategory(p.id).active)
    }
}
