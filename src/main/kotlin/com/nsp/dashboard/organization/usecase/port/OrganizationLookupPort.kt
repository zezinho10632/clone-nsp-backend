package com.nsp.dashboard.organization.usecase.port

import com.nsp.dashboard.organization.domain.PeriodStatus
import java.util.UUID

/** API pública: snapshots imutáveis, sem expor entidades ou repositórios internos. */
data class SectorReference(val id: UUID, val name: String, val active: Boolean)
data class PeriodReference(val id: UUID, val sector: SectorReference, val month: Int, val year: Int, val status: PeriodStatus, val active: Boolean)
data class ClassificationReference(val id: UUID, val name: String, val active: Boolean)
data class ProfessionalCategoryReference(val id: UUID, val name: String, val active: Boolean)

interface OrganizationLookupPort {
    /** Escrita exige transação: trava a competência até o commit. */
    fun resolvePeriodForLaunch(id: UUID): PeriodReference
    fun resolvePeriod(id: UUID): PeriodReference
    fun resolveSector(id: UUID): SectorReference
    fun resolveSector(name: String): SectorReference
    fun listSectors(): List<SectorReference>
    fun listPeriods(sectorId: UUID, year: Int): List<PeriodReference>
    fun listPeriods(years: List<Int>, sectorId: UUID? = null): List<PeriodReference>
    fun listClassifications(): List<ClassificationReference>
    fun listProfessionalCategories(): List<ProfessionalCategoryReference>
    fun resolveClassification(id: UUID): ClassificationReference
    fun resolveProfessionalCategory(id: UUID): ProfessionalCategoryReference
}
