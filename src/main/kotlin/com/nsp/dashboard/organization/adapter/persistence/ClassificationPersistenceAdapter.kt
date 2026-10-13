package com.nsp.dashboard.organization.adapter.persistence

import com.nsp.dashboard.organization.domain.*
import com.nsp.dashboard.organization.usecase.port.ClassificationRepositoryPort
import org.springframework.data.domain.*
import org.springframework.data.jpa.repository.*
import org.springframework.data.repository.findByIdOrNull
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Component
import java.util.UUID

interface ClassificationJpaRepository : JpaRepository<Classification, UUID> {
    @Query("select e from Classification e where lower(trim(e.name)) = :name")
    fun findNormalized(name: String): Classification?
}

@Component
class ClassificationPersistenceAdapter(private val repository: ClassificationJpaRepository) : ClassificationRepositoryPort {
    override fun findById(id: UUID) = repository.findByIdOrNull(id)
    override fun findByName(name: String) = repository.findNormalized(OrganizationNames.normalize(name))
    override fun findAll(pageable: Pageable): Page<Classification> = repository.findAll(pageable)
    override fun listAll(): List<Classification> = repository.findAll(Sort.by("name", "id"))
    override fun save(value: Classification): Classification = try { repository.saveAndFlush(value) } catch (ex: DataIntegrityViolationException) {
        if (ex.mostSpecificCause.message?.contains("uq_classifications_name") == true) throw OrganizationErrors.catalogAlreadyExists(value.name)
        throw ex
    }
}
