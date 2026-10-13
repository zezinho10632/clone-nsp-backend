package com.nsp.dashboard.organization.usecase.port

import com.nsp.dashboard.organization.domain.ProfessionalCategory
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import java.util.UUID

interface ProfessionalCategoryRepositoryPort {
    fun findById(id: UUID): ProfessionalCategory?
    fun findByName(name: String): ProfessionalCategory?
    fun findAll(pageable: Pageable): Page<ProfessionalCategory>
    fun listAll(): List<ProfessionalCategory>
    fun save(value: ProfessionalCategory): ProfessionalCategory
}
