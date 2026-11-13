package com.nsp.dashboard.audit.usecase

import com.nsp.dashboard.audit.domain.*
import com.nsp.dashboard.audit.usecase.command.*
import com.nsp.dashboard.audit.usecase.port.*
import com.nsp.dashboard.audit.usecase.query.ListAuditLogsQuery
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.authorization.*
import com.nsp.dashboard.shared.domain.AuthenticationFailedException
import io.mockk.*
import org.junit.jupiter.api.Test
import org.springframework.data.domain.*
import java.time.*
import java.util.UUID
import kotlin.test.*

class AuditUseCaseTest {
    private val entries = mockk<AuditLogRepositoryPort>()
    private val current = mockk<CurrentUserProvider>()
    private val now = Instant.parse("2030-01-01T00:00:00Z")
    private val author = AuthenticatedUser(UUID.randomUUID(), "autor@exemplo.test", "Autor Fictício", Role.ADMIN, emptySet())
    private val register = RegisterAuditEntryUseCase(entries, current, Clock.fixed(now, ZoneOffset.UTC))

    @Test fun `registra snapshot do autor competencia e detalhes redigidos`() {
        every { current.require() } returns author
        every { entries.append(any()) } answers { firstArg() }
        val result = register.execute(RegisterAuditEntryInput(AuditAction.UPDATE, "User", "Atualizou usuário: Alvo (alvo@exemplo.test)", 1, 2030, "Unidade Fictícia"))
        assertEquals(author.id, result.userId); assertEquals(author.email, result.userEmail); assertEquals(author.name, result.userName)
        assertEquals(now, result.createdAt); assertEquals(4, result.id.version())
        assertEquals(1, result.periodMonth); assertEquals(2030, result.periodYear); assertEquals("Unidade Fictícia", result.sectorName)
        assertEquals("Atualizou usuário: Alvo ([email])", result.details)
        verify(exactly = 1) { entries.append(result) }
    }
    @Test fun `evento detectado pelo sistema fica em nome da conta informada sem exigir autenticacao`() {
        every { current.require() } throws AuthenticationFailedException()
        every { entries.append(any()) } answers { firstArg() }
        val affected = AuditSubject(UUID.randomUUID(), "afetada@exemplo.test", "Conta Afetada")
        val result = register.execute(RegisterAuditEntryInput(AuditAction.SESSION_REVOKE, "Session", "Sessão encerrada pelo sistema", onBehalfOf = affected))
        assertEquals(affected.id, result.userId); assertEquals(affected.email, result.userEmail); assertEquals(affected.name, result.userName)
        verify(exactly = 0) { current.require() }
    }
    @Test fun `sem autor nao grava`() {
        every { current.require() } throws AuthenticationFailedException()
        assertFailsWith<AuthenticationFailedException> { register.execute(RegisterAuditEntryInput(AuditAction.LOG, "Sector", "Registro fictício")) }
        verify(exactly = 0) { entries.append(any()) }
    }
    @Test fun `falha de persistencia se propaga ao caller transacional`() {
        every { current.require() } returns author
        every { entries.append(any()) } throws IllegalStateException("falha fictícia")
        assertFailsWith<IllegalStateException> { register.execute(RegisterAuditEntryInput(AuditAction.LOG, "Sector", "Registro fictício")) }
    }
    @Test fun `consulta combina filtros e fixa ordem recente primeiro`() {
        val filters = AuditLogFilters("UPDATE", "User", author.email, "Unidade Fictícia", 1, 2030)
        val page = slot<Pageable>()
        every { entries.findAll(filters, capture(page)) } returns Page.empty()
        ListAuditLogsQuery(entries).execute(filters, PageRequest.of(2, 5, Sort.by("resource")))
        assertEquals(2, page.captured.pageNumber); assertEquals(5, page.captured.pageSize)
        assertEquals(listOf("createdAt", "id"), page.captured.sort.map { it.property }.toList())
        assertTrue(page.captured.sort.all { it.direction == Sort.Direction.DESC })
    }
}
