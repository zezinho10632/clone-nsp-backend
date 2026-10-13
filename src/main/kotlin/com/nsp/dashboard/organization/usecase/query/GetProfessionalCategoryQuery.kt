package com.nsp.dashboard.organization.usecase.query

import com.nsp.dashboard.organization.domain.ProfessionalCategory
import com.nsp.dashboard.organization.usecase.port.ProfessionalCategoryRepositoryPort
import com.nsp.dashboard.shared.domain.NotFoundException
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Component
class GetProfessionalCategoryQuery(private val repository: ProfessionalCategoryRepositoryPort) {
    @Transactional(readOnly = true)
    fun execute(id: UUID) = repository.findById(id) ?: throw NotFoundException("ProfessionalCategory", id)
}
