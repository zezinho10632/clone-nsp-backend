package com.nsp.dashboard.organization.adapter.persistence

import com.nsp.dashboard.organization.domain.*
import com.nsp.dashboard.organization.usecase.port.SectorRepositoryPort
import org.springframework.data.domain.*
import org.springframework.data.jpa.repository.*
import org.springframework.data.repository.findByIdOrNull
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Component
import java.util.UUID

interface SectorJpaRepository : JpaRepository<Sector, UUID> {
    @Query("select e from Sector e where lower(trim(e.name)) = :name")
    fun findNormalized(name: String): Sector?
}

@Component
class SectorPersistenceAdapter(private val repository: SectorJpaRepository, private val entityManager: jakarta.persistence.EntityManager) : SectorRepositoryPort {
    override fun findById(id: UUID) = repository.findByIdOrNull(id)
    override fun findByName(name: String) = repository.findNormalized(OrganizationNames.normalize(name))
    override fun findAll(pageable: Pageable): Page<Sector> = repository.findAll(pageable)
    override fun listAll(): List<Sector> = repository.findAll(Sort.by("name", "id"))
    override fun insert(value: Sector): Sector = try {
        entityManager.persist(value)
        entityManager.flush()
        value
    } catch (ex: RuntimeException) {
        val constraint = generateSequence<Throwable>(ex) { it.cause }.last().message.orEmpty()
        if (constraint.contains("uq_sectors_name")) throw OrganizationErrors.sectorAlreadyExists(value.name)
        if (constraint.contains("sectors_pkey")) throw OrganizationErrors.sectorAlreadyExists(value.name)
        throw ex
    }
    override fun save(value: Sector): Sector = try { repository.saveAndFlush(value) } catch (ex: DataIntegrityViolationException) {
        if (ex.mostSpecificCause.message?.contains("uq_sectors_name") == true) throw OrganizationErrors.sectorAlreadyExists(value.name)
        throw ex
    }
    override fun delete(value: Sector) { repository.delete(value); repository.flush() }
}
