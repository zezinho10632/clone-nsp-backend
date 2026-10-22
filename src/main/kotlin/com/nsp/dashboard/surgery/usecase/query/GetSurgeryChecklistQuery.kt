package com.nsp.dashboard.surgery.usecase.query

import com.nsp.dashboard.surgery.domain.*
import com.nsp.dashboard.surgery.usecase.port.SurgeryRepositoryPort
import com.nsp.dashboard.surgery.usecase.authorization.SurgeryAccessPolicy
import org.springframework.stereotype.Component
import com.nsp.dashboard.shared.domain.NotFoundException

@Component
class GetSurgeryChecklistQuery(private val repository: SurgeryRepositoryPort, private val access: SurgeryAccessPolicy) {
    fun execute(id: String): SurgeryChecklist {
        val user = access.requireChecklist()
        return repository.get(id)?.takeIf { access.visible(user,it.userId) }
            ?: throw NotFoundException("Checklist", id, message = "Checklist não encontrado")
    }
}
