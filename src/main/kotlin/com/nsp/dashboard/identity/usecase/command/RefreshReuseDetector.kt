package com.nsp.dashboard.identity.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.AuditSubject
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.identity.domain.ClientDevice
import com.nsp.dashboard.identity.domain.DeviceLabel
import com.nsp.dashboard.identity.domain.RefreshReusePolicy
import com.nsp.dashboard.identity.domain.RefreshToken
import com.nsp.dashboard.identity.domain.SessionRevokeReason
import com.nsp.dashboard.identity.usecase.port.UserRepositoryPort
import com.nsp.dashboard.identity.usecase.port.UserSessionRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

/**
 * Detecção de reuso: quando um refresh já trocado reaparece depois da tolerância ([RefreshReusePolicy]), existem duas
 * cópias da mesma sessão e não dá para saber qual é a legítima. A sessão inteira é encerrada (quem estiver com o
 * refresh novo cai na requisição seguinte) e o fato fica na auditoria, em nome da conta afetada. A senha não muda.
 */
@Component
class RefreshReuseDetector(
    private val sessions: UserSessionRepositoryPort,
    private val users: UserRepositoryPort,
    private val closer: SessionCloser,
    private val policy: RefreshReusePolicy,
    private val audit: RegisterAuditEntryUseCase,
    private val clock: Clock,
) {
    /**
     * [presented] é um refresh que não vale mais; [client] é quem o apresentou agora. Transação própria: o encerramento
     * tem de ficar gravado mesmo com a renovação respondendo `TOKEN_INVALID`, que desfaz a transação dela.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    fun inspect(presented: RefreshToken, client: ClientDevice) {
        val now = clock.instant()
        if (!policy.isReuse(presented, now)) return
        // Sessão já encerrada ou vencida: não há o que proteger.
        val session = presented.sessionId?.let(sessions::findById)?.takeIf { it.isActiveAt(now) } ?: return
        val owner = users.findById(session.userId) ?: return
        closer.close(session, by = null, reason = SessionRevokeReason.TOKEN_REUSE)
        audit.execute(
            RegisterAuditEntryInput(
                action = AuditAction.SESSION_REVOKE,
                resource = "Session",
                details = "Sessão de ${owner.name} em ${session.deviceLabel} encerrada pelo sistema: um token de renovação já trocado " +
                    "foi reapresentado (pedido veio de ${DeviceLabel.of(client.userAgent)}, IP ${client.ip ?: "desconhecido"}). Pode ser cópia da sessão.",
                onBehalfOf = AuditSubject(owner.id, owner.email, owner.name),
            ),
        )
    }
}
