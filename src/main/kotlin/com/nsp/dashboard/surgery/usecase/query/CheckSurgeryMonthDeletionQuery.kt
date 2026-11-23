package com.nsp.dashboard.surgery.usecase.query

import com.nsp.dashboard.surgery.domain.SurgeryFilter
import com.nsp.dashboard.surgery.domain.SurgeryCompetence
import com.nsp.dashboard.surgery.domain.SurgeryMonthCount
import com.nsp.dashboard.surgery.usecase.authorization.SurgeryAccessPolicy
import com.nsp.dashboard.surgery.usecase.port.SurgeryRepositoryPort
import org.springframework.stereotype.Component

/** Quantos checklists o "apagar mês" levaria, pela mesma regra da Central (competência gravada e setor; todas as origens). */
@Component
class CheckSurgeryMonthDeletionQuery(private val repository: SurgeryRepositoryPort, private val access: SurgeryAccessPolicy) {
    fun execute(competence: String, sector: String?): SurgeryMonthCount {
        access.requireMonthDelete()
        val month = SurgeryCompetence.requireCompetence(competence); val only = SurgeryCompetence.sector(sector)
        return SurgeryMonthCount.of(month,only,repository.list().filter(SurgeryFilter(month,month,only)::matches))
    }
}
