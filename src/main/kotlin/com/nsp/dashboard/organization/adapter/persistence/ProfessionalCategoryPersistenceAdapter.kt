package com.nsp.dashboard.organization.adapter.persistence

import com.nsp.dashboard.organization.domain.*
import com.nsp.dashboard.organization.usecase.port.ProfessionalCategoryRepositoryPort
import org.springframework.data.domain.*
import org.springframework.data.jpa.repository.*
import org.springframework.data.repository.findByIdOrNull
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Component
import java.util.UUID

interface ProfessionalCategoryJpaRepository : JpaRepository<ProfessionalCategory, UUID> {
    @Query("select e from ProfessionalCategory e where lower(trim(e.name)) = :name")
    fun findNormalized(name: String): ProfessionalCategory?
}

@Component
class ProfessionalCategoryPersistenceAdapter(private val repository: ProfessionalCategoryJpaRepository) : ProfessionalCategoryRepositoryPort {
    override fun findById(id: UUID) = repository.findByIdOrNull(id)
    override fun findByName(name: String) = repository.findNormalized(OrganizationNames.normalize(name))
    override fun findAll(pageable: Pageable): Page<ProfessionalCategory> = repository.findAll(pageable)
    override fun listAll(): List<ProfessionalCategory> = repository.findAll(Sort.by("name", "id"))
    override fun save(value: ProfessionalCategory): ProfessionalCategory = try { repository.saveAndFlush(value) } catch (ex: DataIntegrityViolationException) {
        if (ex.mostSpecificCause.message?.contains("uq_professional_categories_name") == true) throw OrganizationErrors.catalogAlreadyExists(value.name)
        throw ex
    }
}
