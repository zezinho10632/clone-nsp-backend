package com.nsp.dashboard.identity.usecase.query

import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.domain.ScreenCatalog
import com.nsp.dashboard.identity.domain.policy.ScreenAccessPolicy
import com.nsp.dashboard.identity.usecase.authorization.ScreenAccessAuthorization
import com.nsp.dashboard.identity.usecase.port.ScreenAccessRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

data class RoleScreenAccess(val role: Role, val screens: Map<String, Boolean>)

@Component
class GetRoleScreenAccessQuery(private val access: ScreenAccessRepositoryPort, private val authorization: ScreenAccessAuthorization) {
    @Transactional(readOnly = true)
    fun execute(): List<RoleScreenAccess> {
        authorization.requireAdmin()
        return Role.entries.map { role ->
            val enabled = ScreenAccessPolicy.screens(role, access.roleAccess(role), emptyMap())
            RoleScreenAccess(role, ScreenCatalog.screens.associate { it.key to (it.key in enabled) })
        }
    }
}
