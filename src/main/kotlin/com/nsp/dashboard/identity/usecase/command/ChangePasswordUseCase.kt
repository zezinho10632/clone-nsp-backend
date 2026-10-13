package com.nsp.dashboard.identity.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.identity.domain.IdentityErrors
import com.nsp.dashboard.identity.domain.policy.UserManagementPolicy
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.identity.usecase.port.PasswordHasherPort
import com.nsp.dashboard.identity.usecase.port.RefreshTokenRepositoryPort
import com.nsp.dashboard.identity.usecase.port.UserRepositoryPort
import com.nsp.dashboard.shared.domain.AccessDeniedException
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.util.UUID

data class ChangePasswordInput(
    val userId: UUID,
    val newPassword: String,
)

/**
 * Define a senha de um usuário (`PUT /users/{id}/password`).
 *
 * Qualquer autenticado define a **própria**; a de outro usuário exige
 * `USER_UPDATE` (⚠️ permissão inferida pelo nome — o serviço analisado só
 * mostrou que a rota existe e valida o corpo antes de autorizar).
 */
@Component
class ChangePasswordUseCase(
    private val users: UserRepositoryPort,
    private val passwordHasher: PasswordHasherPort,
    private val refreshTokens: RefreshTokenRepositoryPort,
    private val currentUser: CurrentUserProvider,
    private val clock: Clock,
    private val audit: RegisterAuditEntryUseCase,
) {
    @Transactional
    fun execute(input: ChangePasswordInput) {
        val actor = currentUser.require()
        val ownPassword = actor.id == input.userId
        if (!ownPassword && !actor.has(REQUIRED_FOR_OTHERS)) throw AccessDeniedException(REQUIRED_FOR_OTHERS)

        val user = users.findById(input.userId) ?: throw IdentityErrors.userNotFound(input.userId)
        if (!ownPassword && !UserManagementPolicy.canManage(actor.role, user.role)) throw AccessDeniedException()

        user.changePasswordHash(passwordHasher.hash(input.newPassword), clock.instant())
        users.save(user)
        // A senha antiga pode estar comprometida: nenhuma sessão aberta com ela sobrevive.
        refreshTokens.revokeAllOfUser(user.id)
        audit.execute(RegisterAuditEntryInput(AuditAction.PASSWORD_CHANGE, "User", "Alterou senha: ${user.name} ([email])"))
    }

    companion object {
        const val REQUIRED_FOR_OTHERS = "USER_UPDATE"
    }
}
