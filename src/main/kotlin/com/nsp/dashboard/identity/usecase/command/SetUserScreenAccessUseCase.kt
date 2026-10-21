package com.nsp.dashboard.identity.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.domain.IdentityErrors
import com.nsp.dashboard.identity.usecase.authorization.ScreenAccessAuthorization
import com.nsp.dashboard.identity.usecase.port.ScreenAccessRepositoryPort
import com.nsp.dashboard.identity.usecase.port.UserRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Component
class SetUserScreenAccessUseCase(private val access: ScreenAccessRepositoryPort,
    private val authorization: ScreenAccessAuthorization, private val audit: RegisterAuditEntryUseCase, private val users: UserRepositoryPort) {
    @Transactional
    fun execute(userId: UUID, screen: String, allowed: Boolean?) {
        authorization.requireAdmin()
        val user = users.findById(userId) ?: throw IdentityErrors.userNotFound(userId)
        val role = user.role
        authorization.requireEditable(role, screen)
        val before = access.userAccess(userId)[screen]
        access.saveUser(userId, screen, allowed)
        audit.execute(RegisterAuditEntryInput(AuditAction.UPDATE, "UserScreenAccess",
            "User=${userId}; screen=$screen; $before -> $allowed"))
    }
}
