package com.nsp.dashboard.surgery.usecase.query

import com.nsp.dashboard.surgery.domain.*
import com.nsp.dashboard.surgery.usecase.port.SurgeryRepositoryPort
import com.nsp.dashboard.surgery.usecase.authorization.SurgeryAccessPolicy
import org.springframework.stereotype.Component


@Component
class ListSurgeryChecklistsQuery(private val repository: SurgeryRepositoryPort, private val access: SurgeryAccessPolicy) {
    fun execute(filter: SurgeryFilter = SurgeryFilter()): List<SurgeryChecklist> {
        val user = access.requireChecklist()
        return repository.list().filter { access.visible(user,it.userId) && filter.matches(it) }
            .sortedWith(compareByDescending<SurgeryChecklist> { it.procedureDate?.ifEmpty { null } ?: it.competence }.thenByDescending { it.id })
    }
}
