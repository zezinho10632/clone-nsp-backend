package com.nsp.dashboard.birth.usecase.query

import com.nsp.dashboard.birth.domain.*
import com.nsp.dashboard.birth.usecase.port.BirthRepositoryPort
import com.nsp.dashboard.birth.usecase.authorization.BirthAccessPolicy
import org.springframework.stereotype.Component


@Component
class ListBirthChecklistsQuery(private val repository: BirthRepositoryPort, private val access: BirthAccessPolicy) {
    fun execute(filter: BirthFilter = BirthFilter()): List<BirthChecklist> {
        val user = access.requireChecklist()
        return repository.list().filter { access.visible(user,it.userId) && filter.matches(it) }
            .sortedWith(compareByDescending<BirthChecklist> { it.birthDate?.ifEmpty { null } ?: it.competence }.thenByDescending { it.id })
    }
}
