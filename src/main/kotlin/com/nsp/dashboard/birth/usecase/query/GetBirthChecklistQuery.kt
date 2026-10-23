package com.nsp.dashboard.birth.usecase.query

import com.nsp.dashboard.birth.domain.*
import com.nsp.dashboard.birth.usecase.port.BirthRepositoryPort
import com.nsp.dashboard.birth.usecase.authorization.BirthAccessPolicy
import org.springframework.stereotype.Component
import com.nsp.dashboard.shared.domain.NotFoundException

@Component
class GetBirthChecklistQuery(private val repository: BirthRepositoryPort, private val access: BirthAccessPolicy) {
    fun execute(id: String): BirthChecklist {
        val user = access.requireChecklist()
        return repository.get(id)?.takeIf { access.visible(user,it.userId) }
            ?: throw NotFoundException("Checklist", id, message = "Checklist não encontrado")
    }
}
