package com.nsp.dashboard.identity.usecase.query

import com.nsp.dashboard.identity.domain.IdentityErrors
import com.nsp.dashboard.identity.domain.User
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.identity.usecase.port.UserRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

@Component
class GetCurrentUserQuery(
    private val users: UserRepositoryPort,
    private val currentUser: CurrentUserProvider,
) {
    @Transactional(readOnly = true)
    fun execute(): User {
        val id = currentUser.require().id
        return users.findById(id) ?: throw IdentityErrors.userNotFound(id)
    }
}
