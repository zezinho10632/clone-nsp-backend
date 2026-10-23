package com.nsp.dashboard.birth.usecase.query

import com.nsp.dashboard.birth.domain.*
import com.nsp.dashboard.birth.usecase.port.BirthRepositoryPort
import com.nsp.dashboard.birth.usecase.authorization.BirthAccessPolicy
import org.springframework.stereotype.Component


@Component
class GetBirthStatsQuery(private val repository: BirthRepositoryPort, private val access: BirthAccessPolicy) {
    fun execute(filter: BirthFilter = BirthFilter()): BirthStatistics {
        access.requireCentral()
        return BirthStatisticsCalculator.calculate(repository.list(),filter)
    }
}
