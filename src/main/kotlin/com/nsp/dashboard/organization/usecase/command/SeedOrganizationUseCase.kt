package com.nsp.dashboard.organization.usecase.command

import com.nsp.dashboard.organization.domain.*
import com.nsp.dashboard.organization.usecase.port.*
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

data class SeedCatalogEntry(val id: UUID, val name: String, val active: Boolean, val createdAt: Instant, val updatedAt: Instant)
data class SeedPeriodEntry(val id: UUID, val sectorId: UUID, val month: Int, val year: Int, val status: String, val active: Boolean, val createdAt: Instant, val updatedAt: Instant)
data class SeedOrganizationInput(val sectors: List<SeedCatalogEntry>, val periods: List<SeedPeriodEntry>, val classifications: List<SeedCatalogEntry>, val categories: List<SeedCatalogEntry>)

/** API pública exclusiva de desenvolvimento: preserva os IDs fictícios e nunca sobrescreve alterações. */
@Component
@Profile("dev")
class SeedOrganizationUseCase(private val sectors: SectorRepositoryPort, private val periods: PeriodRepositoryPort,
    private val classifications: ClassificationRepositoryPort, private val categories: ProfessionalCategoryRepositoryPort) {
    @Transactional
    fun execute(input: SeedOrganizationInput) {
        input.sectors.forEach { entry ->
            if (sectors.findById(entry.id) == null) {
                check(sectors.findByName(entry.name) == null) { "Seed conflitante com setor cadastrado: ${entry.name}" }
                sectors.insert(Sector(entry.id, OrganizationNames.validate(entry.name), entry.active, entry.createdAt, entry.updatedAt))
            }
        }
        input.classifications.forEach { entry -> if (classifications.findById(entry.id) == null) {
            check(classifications.findByName(entry.name) == null) { "Seed conflitante com classificação cadastrada: ${entry.name}" }
            classifications.save(Classification(entry.id, OrganizationNames.validate(entry.name), entry.active, entry.createdAt, entry.updatedAt))
        } }
        input.categories.forEach { entry -> if (categories.findById(entry.id) == null) {
            check(categories.findByName(entry.name) == null) { "Seed conflitante com categoria cadastrada: ${entry.name}" }
            categories.save(ProfessionalCategory(entry.id, OrganizationNames.validate(entry.name), entry.active, entry.createdAt, entry.updatedAt))
        } }
        input.periods.forEach { entry -> if (periods.findById(entry.id) == null) {
            check(periods.findBySectorAndYear(entry.sectorId, entry.year).none { it.month == entry.month }) { "Seed conflitante com competência cadastrada" }
            periods.insertIfAbsent(Period(entry.id, entry.sectorId, entry.month, entry.year, PeriodStatus.valueOf(entry.status), entry.active, entry.createdAt, entry.updatedAt))
        } }
    }
}
