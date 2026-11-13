package com.nsp.dashboard.identity.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.identity.domain.IdentityErrors
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.domain.SessionRevokeReason
import com.nsp.dashboard.identity.domain.User
import com.nsp.dashboard.identity.domain.policy.UserManagementPolicy
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.identity.usecase.port.UserRepositoryPort
import com.nsp.dashboard.shared.domain.AccessDeniedException
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.util.UUID

/** Atualização parcial: campo `null` significa "não alterar". O e-mail não é editável. */
data class UpdateUserInput(
    val id: UUID,
    val name: String? = null,
    val role: Role? = null,
    val active: Boolean? = null,
)

@Component
class UpdateUserUseCase(
    private val users: UserRepositoryPort,
    private val sessionCloser: SessionCloser,
    private val currentUser: CurrentUserProvider,
    private val clock: Clock,
    private val audit: RegisterAuditEntryUseCase,
) {
    @Transactional
    fun execute(input: UpdateUserInput): User {
        val actor = currentUser.require()
        val user = users.findById(input.id) ?: throw IdentityErrors.userNotFound(input.id)
        val oldName = user.name
        val oldRole = user.role
        val now = clock.instant()
        var deactivated = false

        if (!UserManagementPolicy.canManage(actor.role, user.role)) throw AccessDeniedException()

        input.name?.let { user.rename(it, now) }
        input.role?.takeIf { it != user.role }?.let {
            if (!UserManagementPolicy.canChangeRole(actor.role)) throw AccessDeniedException()
            user.changeRole(it, now)
        }
        input.active?.takeIf { it != user.active }?.let {
            if (!UserManagementPolicy.canChangeActive(actor.role)) throw AccessDeniedException()
            user.changeActive(it, now)
            if (!it) deactivated = true
        }
        val saved = users.save(user)
        if (deactivated) sessionCloser.closeAllOfUser(saved.id, actor.id, SessionRevokeReason.ACCOUNT_DEACTIVATED)
        audit.execute(RegisterAuditEntryInput(AuditAction.UPDATE, "User", "Atualizou usuário: ${saved.name} ([email]) - nome: ${oldName} → ${saved.name}, função: ${oldRole} → ${saved.role}"))
        return saved
    }
}
