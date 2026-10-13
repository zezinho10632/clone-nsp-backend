package com.nsp.dashboard.organization.domain

import com.nsp.dashboard.organization.domain.policy.PeriodLaunchPolicy
import com.nsp.dashboard.shared.domain.ConflictException
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.UUID
import kotlin.test.*

class OrganizationDomainTest {
    private val now = Instant.parse("2030-01-01T00:00:00Z")

    @Test fun `UUID v5 DNS tem vetor conhecido e ignora caixa e espacos externos`() {
        assertEquals(UUID.fromString("2ed6657d-e927-568b-95e1-2665a8aea6a2"), SectorIds.fromName("www.example.com"))
        assertEquals(SectorIds.fromName("Unidade Fictícia"), SectorIds.fromName("  UNIDADE FICTÍCIA  "))
        assertEquals(5, SectorIds.fromName("Unidade Fictícia").version())
    }
    @Test fun `renomear setor preserva identidade autor e data criacao`() {
        val author = UUID.randomUUID()
        val s = Sector.create(" Unidade Fictícia ", now, author)
        val id = s.id
        s.rename(" Nome Atualizado ", now.plusSeconds(1))
        assertEquals(id, s.id)
        assertEquals("Nome Atualizado", s.name)
        assertEquals(now, s.createdAt)
        assertEquals(now.plusSeconds(1), s.updatedAt)
        assertEquals(author, s.createdBy)
    }
    @Test fun `nomes invalidos nao entram no dominio`() {
        for (name in listOf("", " ", "a".repeat(121))) {
            assertFailsWith<IllegalArgumentException> { Sector.create(name, now, null) }
            assertFailsWith<IllegalArgumentException> { Classification.create(name, now) }
            assertFailsWith<IllegalArgumentException> { ProfessionalCategory.create(name, now) }
        }
        assertEquals(120, Sector.create("a".repeat(120), now, null).name.length)
    }
    @Test fun `periodo inicia aberto pode fechar e reabrir com timestamp`() {
        val p = Period.create(UUID.randomUUID(), 1, 2030, now)
        assertEquals(PeriodStatus.OPEN, p.status)
        p.changeStatus(PeriodStatus.CLOSED, now.plusSeconds(1))
        assertEquals(PeriodStatus.CLOSED, p.status)
        assertEquals(now.plusSeconds(1), p.updatedAt)
        p.changeStatus(PeriodStatus.OPEN, now.plusSeconds(2))
        assertEquals(PeriodStatus.OPEN, p.status)
        assertEquals(now, p.createdAt)
    }
    @Test fun `periodo nao permite mes ou ano fora da faixa`() {
        for (month in listOf(0, 13)) assertFailsWith<IllegalArgumentException> { Period.create(UUID.randomUUID(), month, 2030, now) }
        for (year in listOf(1999, 2101)) assertFailsWith<IllegalArgumentException> { Period.create(UUID.randomUUID(), 1, year, now) }
    }
    @Test fun `politica bloqueia lancamentos somente enquanto fechado`() {
        PeriodLaunchPolicy.requireOpen(PeriodStatus.OPEN)
        assertEquals("PERIOD_CLOSED", assertFailsWith<ConflictException> { PeriodLaunchPolicy.requireOpen(PeriodStatus.CLOSED) }.code)
    }
    @Test fun `desativar catalogos preserva identidade e atualiza timestamp`() {
        val c = Classification.create("Classificação Fictícia", now)
        val p = ProfessionalCategory.create("Categoria Fictícia", now)
        c.changeActive(false, now.plusSeconds(1)); p.changeActive(false, now.plusSeconds(1))
        assertFalse(c.active); assertFalse(p.active)
        assertEquals(now, c.createdAt); assertEquals(now.plusSeconds(1), p.updatedAt)
    }
    @Test fun `timestamps tem precisao PostgreSQL para POST e GET permanecerem iguais`() {
        val nanos = Instant.parse("2030-01-01T00:00:00.123456789Z")
        val micros = Instant.parse("2030-01-01T00:00:00.123456Z")
        val sector = Sector.create("Setor Fictício", nanos, null)
        val classification = Classification.create("Classificação Fictícia", nanos)
        val category = ProfessionalCategory.create("Categoria Fictícia", nanos)
        val period = Period.create(sector.id, 1, 2030, nanos)
        assertEquals(micros, sector.createdAt); assertEquals(micros, classification.createdAt)
        assertEquals(micros, category.createdAt); assertEquals(micros, period.createdAt)
        sector.rename("Outro Nome", nanos); classification.changeActive(false, nanos)
        category.changeActive(false, nanos); period.changeStatus(PeriodStatus.CLOSED, nanos)
        assertEquals(micros, sector.updatedAt); assertEquals(micros, classification.updatedAt)
        assertEquals(micros, category.updatedAt); assertEquals(micros, period.updatedAt)
    }

}
