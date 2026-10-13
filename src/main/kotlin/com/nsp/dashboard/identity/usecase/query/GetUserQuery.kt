package com.nsp.dashboard.identity.usecase.query

import com.nsp.dashboard.identity.domain.IdentityErrors
import com.nsp.dashboard.identity.domain.User
import com.nsp.dashboard.identity.usecase.port.UserRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Component
class GetUserQuery(
    private val users: UserRepositoryPort,
) {
    @Transactional(readOnly = true)
    fun execute(id: UUID): User = users.findById(id) ?: throw IdentityErrors.userNotFound(id)
}
