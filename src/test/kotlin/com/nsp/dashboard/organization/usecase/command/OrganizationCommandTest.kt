package com.nsp.dashboard.organization.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.identity.usecase.authorization.*
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.organization.domain.*
import com.nsp.dashboard.organization.usecase.port.*
import com.nsp.dashboard.shared.domain.*
import io.mockk.*
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.*

class OrganizationCommandTest {
    private val audit = mockk<RegisterAuditEntryUseCase>(relaxed = true)
    private val now = Instant.parse("2030-01-01T00:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private val sectors = mockk<SectorRepositoryPort>()
    private val periods = mockk<PeriodRepositoryPort>()

    @Test fun `criar setor grava UUID v4 e autor`() {
        val current = mockk<CurrentUserProvider>()
        val author = AuthenticatedUser(UUID.randomUUID(), "autor@exemplo.test", "Autor Fictício", Role.ADMIN, emptySet())
        every { current.require() } returns author
        every { sectors.findByName(any()) } returns null
        every { sectors.findById(any()) } returns null
        every { sectors.insert(any()) } answers { firstArg() }
        val result = CreateSectorUseCase(sectors, clock, current, audit).execute(CreateSectorInput(" Setor Fictício "))
        assertEquals(4, result.id.version())
        assertEquals(author.id, result.createdBy)
        assertEquals(now, result.createdAt)
    }
    @Test fun `duplicata de setor nao grava`() {
        every { sectors.findByName(any()) } returns Sector.create("Setor Fictício", now, null)
        val ex = assertFailsWith<ConflictException> { CreateSectorUseCase(sectors, clock, mockk(), audit).execute(CreateSectorInput("SETOR FICTÍCIO")) }
        assertEquals("SECTOR_ALREADY_EXISTS", ex.code)
        verify(exactly = 0) { sectors.insert(any()) }
    }
    @Test fun `renomear nao altera ID e recusa nome em uso`() {
        val s = Sector.create("Primeiro Fictício", now.minusSeconds(1), null)
        every { sectors.findById(s.id) } returns s
        every { sectors.findByName("Novo Fictício") } returns null
        every { sectors.save(any()) } answers { firstArg() }
        val result = UpdateSectorUseCase(sectors, clock, audit).execute(UpdateSectorInput(s.id, "Novo Fictício"))
        assertEquals(s.id, result.id)
        assertEquals(now, result.updatedAt)
        every { sectors.findByName("Outro Fictício") } returns Sector.create("Outro Fictício", now, null)
        assertFailsWith<ConflictException> { UpdateSectorUseCase(sectors, clock, audit).execute(UpdateSectorInput(s.id, "Outro Fictício")) }
    }
    @Test fun `lote contabiliza criados ignorados e remove repeticoes`() {
        val s = Sector.create("Setor Fictício", now, null)
        every { sectors.findById(s.id) } returns s
        every { periods.insertIfAbsent(any()) } answers { firstArg<Period>().month == 1 }
        val result = CreatePeriodsUseCase(sectors, periods, clock, audit).execute(CreatePeriodsInput(listOf(2030, 2030), listOf(s.id, s.id), 1, 2))
        assertEquals(1, result.created); assertEquals(1, result.ignored)
        assertEquals(1, result.createdIds.size); assertTrue(result.failed.isEmpty())
        assertEquals(listOf(2030), result.years); assertEquals(listOf(s.name), result.sectors)
        verify(exactly = 2) { periods.insertIfAbsent(any()) }
        verify(exactly = 1) { audit.execute(RegisterAuditEntryInput(AuditAction.BATCH_CREATE, "Period", "Criou 1 períodos, 1 ignorados, 0 falhas")) }
    }
    @Test fun `setor ausente rejeita lote antes de qualquer insercao`() {
        val s = Sector.create("Setor Fictício", now, null)
        val missing = UUID.randomUUID()
        every { sectors.findById(s.id) } returns s
        every { sectors.findById(missing) } returns null
        assertFailsWith<NotFoundException> { CreatePeriodsUseCase(sectors, periods, clock, audit).execute(CreatePeriodsInput(listOf(2030), listOf(s.id, missing), 1, 12)) }
        verify(exactly = 0) { periods.insertIfAbsent(any()); audit.execute(any()) }
    }
    @Test fun `alterar status ausente tem codigo especifico`() {
        every { periods.findByIdForUpdate(any()) } returns null
        val ex = assertFailsWith<NotFoundException> { UpdatePeriodStatusUseCase(periods, clock, audit).execute(UpdatePeriodStatusInput(UUID.randomUUID(), PeriodStatus.CLOSED)) }
        assertEquals("PERIOD_NOT_FOUND", ex.code)
        verify(exactly = 0) { periods.save(any()) }
    }
    @Test fun `alterar status grava novo estado e mantem chave natural`() {
        val p = Period.create(UUID.randomUUID(), 6, 2030, now.minusSeconds(1))
        every { periods.findByIdForUpdate(p.id) } returns p
        every { periods.save(any()) } answers { firstArg() }
        val result = UpdatePeriodStatusUseCase(periods, clock, audit).execute(UpdatePeriodStatusInput(p.id, PeriodStatus.CLOSED))
        assertEquals(PeriodStatus.CLOSED, result.status); assertEquals(now, result.updatedAt)
        assertEquals(6, result.month); assertEquals(2030, result.year)
    }
    @Test fun `excluir setor delega hard delete e ausente nao grava`() {
        val s = Sector.create("Setor Fictício", now, null)
        every { sectors.findById(s.id) } returns s
        every { sectors.delete(s) } just Runs
        DeleteSectorUseCase(sectors, clock, audit).execute(s.id)
        verify(exactly = 1) { sectors.delete(s); audit.execute(RegisterAuditEntryInput(AuditAction.DELETE, "Sector", "Removeu setor: Setor Fictício (exclusão em cascata)")) }
        every { sectors.findById(s.id) } returns null
        assertFailsWith<NotFoundException> { DeleteSectorUseCase(sectors, clock, audit).execute(s.id) }
    }
    @Test fun `exclusao de classificacao e categoria preserva registros inativos`() {
        val classifications = mockk<ClassificationRepositoryPort>()
        val categories = mockk<ProfessionalCategoryRepositoryPort>()
        val c = Classification.create("Classificação Fictícia", now)
        val p = ProfessionalCategory.create("Categoria Fictícia", now)
        every { classifications.findById(c.id) } returns c
        every { categories.findById(p.id) } returns p
        every { classifications.save(any()) } answers { firstArg() }
        every { categories.save(any()) } answers { firstArg() }
        DeleteClassificationUseCase(classifications, clock, audit).execute(c.id)
        DeleteProfessionalCategoryUseCase(categories, clock, audit).execute(p.id)
        assertFalse(c.active); assertFalse(p.active)
        verify { classifications.save(c); categories.save(p) }
    }
}
