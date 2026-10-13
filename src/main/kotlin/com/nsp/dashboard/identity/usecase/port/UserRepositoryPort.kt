package com.nsp.dashboard.identity.usecase.port

import com.nsp.dashboard.identity.domain.User
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import java.util.UUID

interface UserRepositoryPort {
    fun findById(id: UUID): User?

    /** [email] já normalizado. */
    fun findByEmail(email: String): User?

    fun existsByEmail(email: String): Boolean

    fun findAll(pageable: Pageable): Page<User>

    fun save(user: User): User
}
