package com.nsp.dashboard.birth.adapter.persistence

import com.nsp.dashboard.birth.usecase.port.BirthImportPeriodPort
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import com.nsp.dashboard.shared.domain.SameName
import org.springframework.stereotype.Component

/** O Parto Seguro não tem período próprio: vale o fechamento do mês do setor Centro Obstétrico (sem o setor, nunca está fechado). */
@Component
class BirthImportPeriodAdapter(private val organization: OrganizationLookupPort): BirthImportPeriodPort {
    override fun closed(competence: String, lock: Boolean): Boolean {
        val sectors = organization.listSectors().filter { SameName.key(it.name) == SameName.key(SECTOR) }
        return sectors.flatMap { organization.listPeriods(it.id,competence.take(4).toInt()) }
            .filter { it.month == competence.takeLast(2).toInt() }
            .map { if (lock) organization.resolvePeriodForLaunch(it.id) else it }
            .any { it.status.name == "CLOSED" }
    }
    companion object { const val SECTOR = "CENTRO OBSTÉTRICO" }
}
