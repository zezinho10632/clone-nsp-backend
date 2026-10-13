package com.nsp.dashboard.identity.adapter.persistence

import com.nsp.dashboard.identity.domain.IdentityErrors
import com.nsp.dashboard.identity.domain.User
import com.nsp.dashboard.identity.usecase.port.UserRepositoryPort
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Component
import java.util.UUID

interface UserJpaRepository : JpaRepository<User, UUID> {
    fun findByEmail(email: String): User?

    fun existsByEmail(email: String): Boolean
}

@Component
class UserPersistenceAdapter(
    private val repository: UserJpaRepository,
) : UserRepositoryPort {

    override fun findById(id: UUID): User? = repository.findByIdOrNull(id)

    override fun findByEmail(email: String): User? = repository.findByEmail(email)

    override fun existsByEmail(email: String): Boolean = repository.existsByEmail(email)

    override fun findAll(pageable: Pageable): Page<User> = repository.findAll(pageable)

    override fun save(user: User): User =
        try {
            repository.saveAndFlush(user)
        } catch (ex: DataIntegrityViolationException) {
            // Duas criações simultâneas com o mesmo e-mail: a constraint única decide.
            if (ex.mostSpecificCause.message?.contains("uq_users_email") == true) throw IdentityErrors.userAlreadyExists()
            throw ex
        }
}
