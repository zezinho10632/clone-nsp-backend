package com.nsp.dashboard.identity.usecase.query

import com.nsp.dashboard.identity.domain.IdentityErrors
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.domain.ScreenCatalog
import com.nsp.dashboard.identity.domain.policy.ScreenAccessPolicy
import com.nsp.dashboard.identity.usecase.authorization.ScreenAccessAuthorization
import com.nsp.dashboard.identity.usecase.port.ScreenAccessRepositoryPort
import com.nsp.dashboard.identity.usecase.port.UserRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

data class UserScreenAccess(val screen: String, val inherited: Boolean, val override: Boolean?, val effective: Boolean)

@Component
class GetUserScreenAccessQuery(private val access: ScreenAccessRepositoryPort, private val users: UserRepositoryPort,
    private val authorization: ScreenAccessAuthorization) {
    @Transactional(readOnly = true)
    fun execute(userId: UUID): List<UserScreenAccess> {
        authorization.requireAdmin()
        val user = users.findById(userId) ?: throw IdentityErrors.userNotFound(userId)
        val roleAccess = access.roleAccess(user.role)
        val inherited = ScreenAccessPolicy.screens(user.role, roleAccess, emptyMap())
        val overrides = access.userAccess(userId)
        val effective = ScreenAccessPolicy.screens(user.role, roleAccess, overrides)
        return ScreenCatalog.screens.map { UserScreenAccess(it.key, it.key in inherited,
            if (user.role == Role.ADMIN || it.adminOnly) null else overrides[it.key], it.key in effective) }
    }
}
