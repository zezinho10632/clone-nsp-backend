package com.nsp.dashboard.organization.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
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

class OrganizationCatalogCommandTest {
    private val audit = mockk<RegisterAuditEntryUseCase>(relaxed = true)
    private val now = Instant.parse("2030-01-01T00:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private val classifications = mockk<ClassificationRepositoryPort>()
    private val categories = mockk<ProfessionalCategoryRepositoryPort>()

    @Test fun `criar classificacao grava nome normalizado e data`() {
        every { classifications.findByName(any()) } returns null
        every { classifications.save(any()) } answers { firstArg() }
        val result = CreateClassificationUseCase(classifications, clock, audit).execute(CreateClassificationInput(" Classificação Fictícia "))
        assertEquals("Classificação Fictícia", result.name); assertEquals(now, result.createdAt)
        assertEquals(4, result.id.version()); assertTrue(result.active)
        verify(exactly = 1) { audit.execute(RegisterAuditEntryInput(AuditAction.INSERT, "Classification", "Criou classificação: Classificação Fictícia")) }
    }
    @Test fun `criar categoria grava nome normalizado e data`() {
        every { categories.findByName(any()) } returns null
        every { categories.save(any()) } answers { firstArg() }
        val result = CreateProfessionalCategoryUseCase(categories, clock, audit).execute(CreateProfessionalCategoryInput(" Categoria Fictícia "))
        assertEquals("Categoria Fictícia", result.name); assertEquals(now, result.createdAt)
        assertEquals(4, result.id.version()); assertTrue(result.active)
        verify(exactly = 1) { audit.execute(RegisterAuditEntryInput(AuditAction.INSERT, "ProfessionalCategory", "Criou categoria profissional: Categoria Fictícia")) }
    }
    @Test fun `duplicatas de catalogos nao gravam`() {
        every { classifications.findByName(any()) } returns Classification.create("Nome Fictício", now)
        every { categories.findByName(any()) } returns ProfessionalCategory.create("Nome Fictício", now)
        assertEquals("DUPLICATE_RESOURCE", assertFailsWith<ConflictException> { CreateClassificationUseCase(classifications, clock, audit).execute(CreateClassificationInput("Nome Fictício")) }.code)
        assertFailsWith<ConflictException> { CreateProfessionalCategoryUseCase(categories, clock, audit).execute(CreateProfessionalCategoryInput("Nome Fictício")) }
        verify(exactly = 0) { classifications.save(any()); categories.save(any()); audit.execute(any()) }
    }
    @Test fun `atualizar classificacao e categoria preserva ids e aceita manter proprio nome`() {
        val c = Classification.create("Classificação Fictícia", now.minusSeconds(1))
        val p = ProfessionalCategory.create("Categoria Fictícia", now.minusSeconds(1))
        every { classifications.findById(c.id) } returns c
        every { categories.findById(p.id) } returns p
        every { classifications.findByName(c.name) } returns c
        every { categories.findByName(p.name) } returns p
        every { classifications.save(any()) } answers { firstArg() }
        every { categories.save(any()) } answers { firstArg() }
        val changedC = UpdateClassificationUseCase(classifications, clock, audit).execute(UpdateClassificationInput(c.id, c.name, false))
        val changedP = UpdateProfessionalCategoryUseCase(categories, clock, audit).execute(UpdateProfessionalCategoryInput(p.id, p.name, false))
        assertEquals(c.id, changedC.id); assertEquals(p.id, changedP.id)
        assertEquals(now, changedC.updatedAt); assertFalse(changedP.active)
    }
    @Test fun `renomear catalogos recusa nome em uso`() {
        val c = Classification.create("Classificação Fictícia", now)
        val p = ProfessionalCategory.create("Categoria Fictícia", now)
        every { classifications.findById(c.id) } returns c
        every { categories.findById(p.id) } returns p
        every { classifications.findByName("Outro Nome") } returns Classification.create("Outro Nome", now)
        every { categories.findByName("Outro Nome") } returns ProfessionalCategory.create("Outro Nome", now)
        assertFailsWith<ConflictException> { UpdateClassificationUseCase(classifications, clock, audit).execute(UpdateClassificationInput(c.id, "Outro Nome")) }
        assertFailsWith<ConflictException> { UpdateProfessionalCategoryUseCase(categories, clock, audit).execute(UpdateProfessionalCategoryInput(p.id, "Outro Nome")) }
        verify(exactly = 0) { classifications.save(any()); categories.save(any()); audit.execute(any()) }
    }
    @Test fun `atualizacao e exclusao de catalogos ausentes retornam NOT_FOUND`() {
        val id = UUID.randomUUID()
        every { classifications.findById(id) } returns null
        every { categories.findById(id) } returns null
        assertFailsWith<NotFoundException> { UpdateClassificationUseCase(classifications, clock, audit).execute(UpdateClassificationInput(id, "Nome")) }
        assertFailsWith<NotFoundException> { UpdateProfessionalCategoryUseCase(categories, clock, audit).execute(UpdateProfessionalCategoryInput(id, "Nome")) }
        assertFailsWith<NotFoundException> { DeleteClassificationUseCase(classifications, clock, audit).execute(id) }
        assertFailsWith<NotFoundException> { DeleteProfessionalCategoryUseCase(categories, clock, audit).execute(id) }
    }
}
