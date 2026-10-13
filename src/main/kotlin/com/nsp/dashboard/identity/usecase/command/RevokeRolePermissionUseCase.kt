package com.nsp.dashboard.identity.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.identity.domain.IdentityErrors
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.port.PermissionRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/** Revoga uma permissão de um papel. Idempotente. Vale já na requisição seguinte. */
@Component
class RevokeRolePermissionUseCase(
    private val permissions: PermissionRepositoryPort,
    private val audit: RegisterAuditEntryUseCase,
) {
    @Transactional
    fun execute(role: Role, permissionId: UUID) {
        val permission = permissions.findById(permissionId) ?: throw IdentityErrors.permissionNotFound(permissionId)
        permissions.revoke(role, permissionId)
        audit.execute(RegisterAuditEntryInput(AuditAction.REMOVE_PERMISSION, "RolePermission", "Removeu permissão ${permission.name} da função ${role}"))
    }
}
