package com.nsp.dashboard.identity.usecase.query

import com.nsp.dashboard.identity.domain.Permission
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.port.PermissionRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

@Component
class ListRolePermissionsQuery(
    private val permissions: PermissionRepositoryPort,
) {
    @Transactional(readOnly = true)
    fun execute(role: Role): List<Permission> = permissions.findByRole(role)
}
