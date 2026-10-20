package com.nsp.dashboard.monitoring.usecase.command

import com.nsp.dashboard.monitoring.domain.*
import com.nsp.dashboard.monitoring.usecase.authorization.MonitoringAccessPolicy
import com.nsp.dashboard.monitoring.usecase.port.MonitoringRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.temporal.ChronoUnit
import java.util.UUID

data class SendMonitoringUnitResult(val sent: MonitoringSent, val progress: MonitoringProgress, val result: MonitoringIndicatorResult)
@Component
class SendMonitoringUnitUseCase(private val repository: MonitoringRepositoryPort, private val access: MonitoringAccessPolicy, private val publish: PublishMonitoringIndicatorsUseCase, private val clock: Clock) {
    @Transactional
    fun execute(competence: String, sectorId: UUID): SendMonitoringUnitResult {
        access.require("SEND")
        val unit = access.unit(competence, sectorId, lock = true)
        val progress = MonitoringCalculations.progress(repository.entries(listOf(unit.periodId)).map { it.data }, repository.fields(), unit.quotas)
        val user = access.user()
        val sent = MonitoringSent(clock.instant().truncatedTo(ChronoUnit.MICROS), user.id, user.name, progress.done, progress.quota)
        repository.saveDistribution(unit.copy(sent = sent))
        val calculation = publish.execute(unit)
        return SendMonitoringUnitResult(sent, progress, calculation.result)
    }
}
