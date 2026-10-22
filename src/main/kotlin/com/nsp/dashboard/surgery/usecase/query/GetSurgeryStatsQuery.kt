package com.nsp.dashboard.surgery.usecase.query

import com.nsp.dashboard.surgery.domain.*
import com.nsp.dashboard.surgery.usecase.port.SurgeryRepositoryPort
import com.nsp.dashboard.surgery.usecase.authorization.SurgeryAccessPolicy
import org.springframework.stereotype.Component


@Component
class GetSurgeryStatsQuery(private val repository: SurgeryRepositoryPort, private val access: SurgeryAccessPolicy) {
    fun execute(filter: SurgeryFilter = SurgeryFilter()): SurgeryStatistics {
        access.requireCentral()
        return SurgeryStatisticsCalculator.calculate(repository.list(),filter)
    }
}
