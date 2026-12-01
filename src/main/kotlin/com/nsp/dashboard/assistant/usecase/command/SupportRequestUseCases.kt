package com.nsp.dashboard.assistant.usecase.command

import com.nsp.dashboard.assistant.config.AssistantProperties
import com.nsp.dashboard.assistant.domain.SupportRequest
import com.nsp.dashboard.assistant.domain.SupportRequestStatus
import com.nsp.dashboard.assistant.usecase.port.AssistantTurn
import com.nsp.dashboard.assistant.usecase.port.SupportRequestPort
import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.shared.domain.AccessDeniedException
import com.nsp.dashboard.shared.domain.NotFoundException
import com.nsp.dashboard.shared.domain.ValidationException
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.temporal.ChronoUnit
import java.util.UUID

const val SUPPORT_REQUEST_PERMISSION = "ASSISTANT_REQUEST_MANAGE"

data class SendSupportRequestInput(val message: String?, val screen: String?, val conversation: List<AssistantTurn>)

/**
 * "Mandar este pedido ao NSP": qualquer pessoa logada grava o pedido com a tela e as últimas mensagens (só texto).
 * Desligado por `nsp.assistant.support-requests.enabled=false`: o chat volta a só sugerir falar com o NSP.
 */
@Component
class SendSupportRequestUseCase(private val requests: SupportRequestPort, private val current: CurrentUserProvider,
    private val audit: RegisterAuditEntryUseCase, private val properties: AssistantProperties, private val clock: Clock) {
    @Transactional
    fun execute(input: SendSupportRequestInput): SupportRequest {
        if (!properties.supportRequests.enabled) throw ValidationException("supportRequests", "O envio de pedidos ao NSP está desligado")
        val user = current.require()
        val request = SupportRequest(UUID.randomUUID(), user.id, user.name.take(160), clock.instant().truncatedTo(ChronoUnit.MICROS),
            input.screen?.trim()?.take(200)?.ifEmpty { null }, SupportRequest.message(input.message),
            SupportRequest.summarize(input.conversation.map { it.fromUser to it.text }))
        requests.save(request)
        audit.execute(RegisterAuditEntryInput(AuditAction.CREATE, "Pedidos ao NSP", "Mandou um pedido ao NSP pelo assistente (${request.id})${request.screen?.let { " na tela $it" } ?: ""}"))
        return request
    }
}

/** O administrador marca o pedido como resolvido; fica na auditoria com quem resolveu. */
@Component
class ResolveSupportRequestUseCase(private val requests: SupportRequestPort, private val current: CurrentUserProvider,
    private val audit: RegisterAuditEntryUseCase, private val clock: Clock) {
    @Transactional
    fun execute(id: UUID): SupportRequest {
        val user = current.require()
        if (!user.has(SUPPORT_REQUEST_PERMISSION)) throw AccessDeniedException(SUPPORT_REQUEST_PERMISSION)
        val resolved = (requests.find(id) ?: throw NotFoundException("SupportRequest", id)).resolve(user.id, user.name.take(160), clock.instant().truncatedTo(ChronoUnit.MICROS))
        requests.update(resolved)
        audit.execute(RegisterAuditEntryInput(AuditAction.UPDATE, "Pedidos ao NSP", "Marcou como resolvido o pedido de ${resolved.requestedByName} ($id)"))
        return resolved
    }
}

@Component
class ListSupportRequestsQuery(private val requests: SupportRequestPort, private val current: CurrentUserProvider) {
    fun execute(status: SupportRequestStatus?, limit: Int = 200): List<SupportRequest> {
        if (!current.require().has(SUPPORT_REQUEST_PERMISSION)) throw AccessDeniedException(SUPPORT_REQUEST_PERMISSION)
        return requests.list(status, limit.coerceIn(1, 500))
    }
}
