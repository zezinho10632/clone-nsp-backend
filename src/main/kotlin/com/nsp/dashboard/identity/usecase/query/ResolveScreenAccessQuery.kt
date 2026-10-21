package com.nsp.dashboard.identity.usecase.query

import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.domain.policy.ScreenAccessPolicy
import com.nsp.dashboard.identity.usecase.port.ScreenAccessRepositoryPort
import com.nsp.dashboard.identity.usecase.port.PermissionRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

data class ResolvedScreenAccess(val screens: Set<String>, val permissions: Set<String>)

@Component
class ResolveScreenAccessQuery(private val access: ScreenAccessRepositoryPort, private val permissions: PermissionRepositoryPort) {
    @Transactional(readOnly = true)
    fun execute(userId: UUID, role: Role): ResolvedScreenAccess {
        val roleAccess = access.roleAccess(role); val overrides = access.userAccess(userId)
        return ResolvedScreenAccess(ScreenAccessPolicy.screens(role, roleAccess, overrides),
            ScreenAccessPolicy.permissions(role, permissions.findNamesByRole(role), roleAccess, overrides))
    }
}
