package com.nsp.dashboard.assistant

import com.nsp.dashboard.assistant.config.AssistantProperties
import com.nsp.dashboard.assistant.domain.SupportRequest
import com.nsp.dashboard.assistant.domain.SupportRequestStatus
import com.nsp.dashboard.assistant.usecase.command.*
import com.nsp.dashboard.assistant.usecase.port.AssistantTurn
import com.nsp.dashboard.assistant.usecase.port.SupportRequestPort
import com.nsp.dashboard.assistant.usecase.query.AskAssistantQuery
import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.authorization.AuthenticatedUser
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.shared.domain.AccessDeniedException
import com.nsp.dashboard.shared.domain.NotFoundException
import com.nsp.dashboard.shared.domain.ValidationException
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.*

class SupportRequestsTest {
    private val clock = Clock.fixed(Instant.parse("2026-12-01T12:00:00Z"), ZoneOffset.UTC)
    private val person = AuthenticatedUser(UUID.randomUUID(), "pessoa@exemplo.test", "Pessoa Fictícia", Role.COLLABORATOR, emptySet())
    private val admin = AuthenticatedUser(UUID.randomUUID(), "admin@exemplo.test", "Admin Fictício", Role.ADMIN, setOf(SUPPORT_REQUEST_PERMISSION))
    private var user = person
    private val current = mockk<CurrentUserProvider> { every { require() } answers { user } }
    private val audit = mockk<RegisterAuditEntryUseCase>(relaxed = true)
    private val store = mutableMapOf<UUID, SupportRequest>()
    private val port = object : SupportRequestPort {
        override fun save(request: SupportRequest) { store[request.id] = request }
        override fun find(id: UUID) = store[id]
        override fun update(request: SupportRequest) { store[request.id] = request }
        override fun list(status: SupportRequestStatus?, limit: Int) = store.values.filter { status == null || it.status == status }.sortedByDescending { it.requestedAt }.take(limit)
    }
    private fun properties(enabled: Boolean = true) = AssistantProperties().also { it.supportRequests.enabled = enabled }
    private val conversation = listOf(AssistantTurn(true, "como faço isso?"), AssistantTurn(false, "Não encontrei no manual."))

    @Test fun `qualquer pessoa manda o pedido com a tela e o resumo da conversa, e a criacao vai para a auditoria`() {
        val saved = SendSupportRequestUseCase(port, current, audit, properties(), clock).execute(SendSupportRequestInput("  Preciso de uma coluna nova  ", "Boletim do monitoramento", conversation))
        assertEquals("Preciso de uma coluna nova", saved.message)
        assertEquals("Boletim do monitoramento", saved.screen)
        assertEquals("Pessoa: como faço isso?\nAssistente: Não encontrei no manual.", saved.conversation)
        assertEquals(SupportRequestStatus.OPEN, saved.status)
        assertEquals(saved, store[saved.id])
        val input = slot<RegisterAuditEntryInput>(); verify { audit.execute(capture(input)) }
        assertEquals(AuditAction.CREATE, input.captured.action); assertTrue(saved.id.toString() in input.captured.details)
    }

    @Test fun `pedido vazio, grande demais ou com o envio desligado e recusado e nada e gravado`() {
        val send = SendSupportRequestUseCase(port, current, audit, properties(), clock)
        assertFailsWith<ValidationException> { send.execute(SendSupportRequestInput("   ", null, emptyList())) }
        assertFailsWith<ValidationException> { send.execute(SendSupportRequestInput("x".repeat(2001), null, emptyList())) }
        assertFailsWith<ValidationException> { SendSupportRequestUseCase(port, current, audit, properties(false), clock).execute(SendSupportRequestInput("oi", null, emptyList())) }
        assertTrue(store.isEmpty()); verify(exactly = 0) { audit.execute(any()) }
    }

    @Test fun `so o administrador lista e resolve, e resolver duas vezes e recusado`() {
        val saved = SendSupportRequestUseCase(port, current, audit, properties(), clock).execute(SendSupportRequestInput("Pedido", null, emptyList()))
        assertFailsWith<AccessDeniedException> { ListSupportRequestsQuery(port, current).execute(null) }
        assertFailsWith<AccessDeniedException> { ResolveSupportRequestUseCase(port, current, audit, clock).execute(saved.id) }
        user = admin
        assertEquals(listOf(saved.id), ListSupportRequestsQuery(port, current).execute(SupportRequestStatus.OPEN).map { it.id })
        val resolve = ResolveSupportRequestUseCase(port, current, audit, clock)
        val resolved = resolve.execute(saved.id)
        assertEquals(SupportRequestStatus.RESOLVED, resolved.status); assertEquals(admin.id, resolved.resolvedBy); assertEquals("Admin Fictício", resolved.resolvedByName)
        assertTrue(ListSupportRequestsQuery(port, current).execute(SupportRequestStatus.OPEN).isEmpty())
        assertFailsWith<ValidationException> { resolve.execute(saved.id) }
        assertFailsWith<NotFoundException> { resolve.execute(UUID.randomUUID()) }
        val input = mutableListOf<RegisterAuditEntryInput>(); verify(atLeast = 2) { audit.execute(capture(input)) }
        assertEquals(AuditAction.UPDATE, input.last().action)
    }

    @Test fun `o resumo da conversa guarda so as ultimas trocas e corta no tamanho maximo`() {
        val many = (1..20).map { (it % 2 == 0) to "mensagem $it ${"a".repeat(1500)}" }
        val summary = SupportRequest.summarize(many)
        assertTrue(summary.length <= SupportRequest.MAX_CONVERSATION)
        assertTrue("mensagem 20 " in summary)
        assertFalse("mensagem 1 " in summary)
    }

    @Test fun `a linha PEDIDO sim do modelo liga o botao e some do texto`() {
        assertEquals("Não encontrei.\nFONTES:" to true, AskAssistantQuery.splitRequest("Não encontrei.\nPEDIDO: sim\nFONTES:").let { it.first.replace("\n\n", "\n") to it.second })
        assertEquals("Resposta normal." to false, AskAssistantQuery.splitRequest("Resposta normal."))
    }
}
