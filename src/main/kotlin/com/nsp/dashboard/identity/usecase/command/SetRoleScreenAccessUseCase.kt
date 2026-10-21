package com.nsp.dashboard.identity.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.domain.IdentityErrors
import com.nsp.dashboard.identity.usecase.authorization.ScreenAccessAuthorization
import com.nsp.dashboard.identity.domain.policy.ScreenAccessPolicy
import com.nsp.dashboard.identity.usecase.port.PermissionRepositoryPort
import com.nsp.dashboard.identity.usecase.port.ScreenAccessRepositoryPort
import org.springframework.data.domain.Pageable
import com.nsp.dashboard.identity.usecase.port.UserRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Component
class SetRoleScreenAccessUseCase(private val access: ScreenAccessRepositoryPort,
    private val authorization: ScreenAccessAuthorization, private val audit: RegisterAuditEntryUseCase,
    private val permissions: PermissionRepositoryPort) {
    @Transactional
    fun execute(role: Role, screen: String, allowed: Boolean) {
        authorization.requireAdmin()
        
        authorization.requireEditable(role, screen)
        val before = access.roleAccess(role)[screen]
        access.saveRole(role, screen, allowed)
        // A tela do cargo e as permissões do cargo andam juntas: o editor avançado mostra o mesmo estado.
        val after = ScreenAccessPolicy.screens(role, access.roleAccess(role), emptyMap())
        val (grant, revoke) = ScreenAccessPolicy.roleSync(after, screen, allowed)
        val ids = permissions.findAll(Pageable.unpaged()).content.associate { it.name to it.id }
        grant.mapNotNull(ids::get).forEach { permissions.grant(role, it) }
        revoke.mapNotNull(ids::get).forEach { permissions.revoke(role, it) }
        audit.execute(RegisterAuditEntryInput(AuditAction.UPDATE, "RoleScreenAccess",
            "Role=${role}; screen=$screen; $before -> $allowed"))
    }
}
