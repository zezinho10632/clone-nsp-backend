package com.nsp.dashboard.birth.usecase.query

import com.nsp.dashboard.birth.domain.BirthFilter
import com.nsp.dashboard.birth.domain.BirthCompetence
import com.nsp.dashboard.birth.domain.BirthMonthCount
import com.nsp.dashboard.birth.usecase.authorization.BirthAccessPolicy
import com.nsp.dashboard.birth.usecase.port.BirthRepositoryPort
import org.springframework.stereotype.Component

/** Quantos checklists o "apagar mês" levaria, pela mesma regra da Central (competência gravada; todas as origens). */
@Component
class CheckBirthMonthDeletionQuery(private val repository: BirthRepositoryPort, private val access: BirthAccessPolicy) {
    fun execute(competence: String): BirthMonthCount {
        access.requireMonthDelete()
        val month = BirthCompetence.requireCompetence(competence)
        return BirthMonthCount.of(month,repository.list().filter(BirthFilter(month,month)::matches))
    }
}
