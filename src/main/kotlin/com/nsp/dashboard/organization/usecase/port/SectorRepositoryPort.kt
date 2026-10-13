package com.nsp.dashboard.organization.usecase.port

import com.nsp.dashboard.organization.domain.Sector
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import java.util.UUID

interface SectorRepositoryPort {
    fun findById(id: UUID): Sector?
    fun findByName(name: String): Sector?
    fun findAll(pageable: Pageable): Page<Sector>
    fun listAll(): List<Sector>
    fun insert(value: Sector): Sector
    fun save(value: Sector): Sector
    fun delete(value: Sector)
}
