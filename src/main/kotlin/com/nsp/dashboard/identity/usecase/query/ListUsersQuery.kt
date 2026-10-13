package com.nsp.dashboard.identity.usecase.query

import com.nsp.dashboard.identity.domain.User
import com.nsp.dashboard.identity.usecase.port.UserRepositoryPort
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

/** Lista todos os usuários, ativos e inativos (a desativação não os remove da listagem). */
@Component
class ListUsersQuery(
    private val users: UserRepositoryPort,
) {
    @Transactional(readOnly = true)
    fun execute(pageable: Pageable): Page<User> = users.findAll(pageable)
}
