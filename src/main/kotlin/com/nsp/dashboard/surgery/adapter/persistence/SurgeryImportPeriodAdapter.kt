package com.nsp.dashboard.surgery.adapter.persistence

import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import com.nsp.dashboard.surgery.domain.SurgeryCatalog
import com.nsp.dashboard.surgery.usecase.port.SurgeryImportPeriodPort
import com.nsp.dashboard.shared.domain.SameName
import org.springframework.stereotype.Component

@Component
class SurgeryImportPeriodAdapter(private val organization: OrganizationLookupPort): SurgeryImportPeriodPort {
    override fun closed(sector: String, competence: String, lock: Boolean): Boolean {
        val name = SameName.key(SurgeryCatalog.sectors.getValue(sector))
        val sectors = organization.listSectors().filter { SameName.key(it.name) == name || SameName.key(it.name) == SameName.key(sector) }
        return sectors.flatMap { organization.listPeriods(it.id,competence.take(4).toInt()) }
            .filter { it.month == competence.takeLast(2).toInt() }
            .map { if (lock) organization.resolvePeriodForLaunch(it.id) else it }
            .any { it.status.name == "CLOSED" }
    }
}
