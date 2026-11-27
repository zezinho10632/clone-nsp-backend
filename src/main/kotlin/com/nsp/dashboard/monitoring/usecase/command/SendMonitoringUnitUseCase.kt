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
/** Envio do colaborador: marca a unidade para aprovação. O Dashboard só muda quando o administrador aprova. */
@Component
class SendMonitoringUnitUseCase(private val repository: MonitoringRepositoryPort, private val access: MonitoringAccessPolicy, private val clock: Clock) {
    @Transactional
    fun execute(competence: String, sectorId: UUID): SendMonitoringUnitResult {
        access.require("SEND")
        val unit = access.unit(competence, sectorId, lock = true)
        access.requireUnitSend(unit)
        val entries = repository.entries(listOf(unit.periodId)).map { it.data }; val fields = repository.fields()
        val sectorName = access.period(competence, sectorId).sector.name
        val rules = repository.sectorRules().of(sectorId, sectorName, competence)
        val progress = MonitoringCalculations.progress(entries, fields, unit.quotas, rules)
        val user = access.user()
        val sent = MonitoringSent(clock.instant().truncatedTo(ChronoUnit.MICROS), user.id, user.name, progress.done, progress.quota)
        repository.saveDistribution(unit.copy(sent = sent, approved = null))
        return SendMonitoringUnitResult(sent, progress, MonitoringCalculations.calculate(entries, fields, repository.choices(listOf(unit.periodId))[unit.periodId].orEmpty().mapValues { it.value.questionKey }, mapOf(sectorId to rules.profile)).result)
    }
}
