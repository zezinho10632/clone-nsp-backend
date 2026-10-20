package com.nsp.dashboard.identity.usecase.query

import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.port.UserRepositoryPort
import com.nsp.dashboard.shared.domain.NotFoundException
import org.springframework.stereotype.Component
import java.util.UUID

/** Referência pública de identidade, sem expor a entidade nem credenciais. */
data class UserReference(val id: UUID, val name: String, val email: String, val role: Role, val active: Boolean)

@Component
class GetUserReferenceQuery(private val users: UserRepositoryPort) {
    fun execute(id: UUID): UserReference {
        val user = users.findById(id) ?: throw NotFoundException("User", id)
        return UserReference(user.id, user.name, user.email, user.role, user.active)
    }
}
