package com.nsp.dashboard.organization.domain

import com.nsp.dashboard.shared.domain.ConflictException
import com.nsp.dashboard.shared.domain.NotFoundException
import java.util.UUID

object OrganizationErrors {
    fun sectorAlreadyExists(name: String) = ConflictException("Setor com nome ${name.trim()} já existe", "SECTOR_ALREADY_EXISTS")
    fun periodNotFound(id: UUID) = NotFoundException("Period", id, "PERIOD_NOT_FOUND", "Período não encontrado")
    // não observado: conflito dos catálogos segue o padrão de conflitos do setor.
    fun catalogAlreadyExists(name: String) = ConflictException("Registro com nome ${name.trim()} já existe", "DUPLICATE_RESOURCE")
}
