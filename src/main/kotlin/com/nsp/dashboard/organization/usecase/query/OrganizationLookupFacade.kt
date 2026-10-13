package com.nsp.dashboard.organization.usecase.query

import com.nsp.dashboard.organization.domain.*
import com.nsp.dashboard.organization.usecase.port.*
import com.nsp.dashboard.shared.domain.NotFoundException
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Component
@Transactional(readOnly = true)
class OrganizationLookupFacade(
    private val sectors: SectorRepositoryPort,
    private val periods: PeriodRepositoryPort,
    private val classifications: ClassificationRepositoryPort,
    private val categories: ProfessionalCategoryRepositoryPort,
) : OrganizationLookupPort {
    @Transactional
    override fun resolvePeriodForLaunch(id: UUID): PeriodReference {
        val p = periods.findByIdForUpdate(id) ?: throw OrganizationErrors.periodNotFound(id)
        return PeriodReference(p.id, resolveSector(p.sectorId), p.month, p.year, p.status, p.active)
    }
    override fun resolvePeriod(id: UUID): PeriodReference {
        val p = periods.findById(id) ?: throw OrganizationErrors.periodNotFound(id)
        return PeriodReference(p.id, resolveSector(p.sectorId), p.month, p.year, p.status, p.active)
    }
    override fun resolveSector(id: UUID) = sector(sectors.findById(id) ?: throw NotFoundException("Sector", id))
    override fun resolveSector(name: String) = sector(sectors.findByName(name) ?: throw NotFoundException("Sector", name))
    override fun listSectors() = sectors.listAll().map(::sector)
    override fun listPeriods(sectorId: UUID, year: Int): List<PeriodReference> {
        val sector = resolveSector(sectorId)
        return periods.findBySectorAndYear(sectorId, year).map { PeriodReference(it.id, sector, it.month, it.year, it.status, it.active) }
    }
    override fun listPeriods(years: List<Int>, sectorId: UUID?): List<PeriodReference> {
        val sectorIndex = listSectors().associateBy { it.id }
        sectorId?.let { resolveSector(it) }
        return periods.findByYears(years, sectorId).map { PeriodReference(it.id, sectorIndex.getValue(it.sectorId), it.month, it.year, it.status, it.active) }
    }
    override fun listClassifications() = classifications.listAll().map { ClassificationReference(it.id, it.name, it.active) }
    override fun listProfessionalCategories() = categories.listAll().map { ProfessionalCategoryReference(it.id, it.name, it.active) }
    override fun resolveClassification(id: UUID): ClassificationReference {
        val c = classifications.findById(id) ?: throw NotFoundException("Classification", id)
        return ClassificationReference(c.id, c.name, c.active)
    }
    override fun resolveProfessionalCategory(id: UUID): ProfessionalCategoryReference {
        val c = categories.findById(id) ?: throw NotFoundException("ProfessionalCategory", id)
        return ProfessionalCategoryReference(c.id, c.name, c.active)
    }
    private fun sector(s: Sector) = SectorReference(s.id, s.name, s.active)
}
