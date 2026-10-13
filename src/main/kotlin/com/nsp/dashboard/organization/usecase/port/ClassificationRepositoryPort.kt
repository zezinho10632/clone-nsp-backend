package com.nsp.dashboard.organization.usecase.port

import com.nsp.dashboard.organization.domain.Classification
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import java.util.UUID

interface ClassificationRepositoryPort {
    fun findById(id: UUID): Classification?
    fun findByName(name: String): Classification?
    fun findAll(pageable: Pageable): Page<Classification>
    fun listAll(): List<Classification>
    fun save(value: Classification): Classification
}
