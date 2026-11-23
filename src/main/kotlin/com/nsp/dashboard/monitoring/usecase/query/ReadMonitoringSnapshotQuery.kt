package com.nsp.dashboard.monitoring.usecase.query

import com.nsp.dashboard.monitoring.domain.*
import com.nsp.dashboard.monitoring.usecase.authorization.MonitoringAccessPolicy
import com.nsp.dashboard.monitoring.usecase.port.MonitoringRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.annotation.Isolation
import java.util.UUID

@Component
class ReadMonitoringSnapshotQuery(private val repository: MonitoringRepositoryPort, private val access: MonitoringAccessPolicy) {
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun execute(competence: String, sectorId: UUID? = null, panel: Boolean = false): MonitoringSnapshot {
        access.requireEntryRead(); MonitoringCompetence.parse(competence)
        sectorId?.let { if (panel) access.panelUnit(competence, it) else access.unit(competence, it) }
        val distributions = repository.distributions(competence).filter { (if (panel) access.visibleInPanel(it) else access.visible(it)) && (sectorId == null || it.sectorId == sectorId) }
        val ids = distributions.map { it.periodId }
        val choices = repository.choices(ids); val entries = repository.entries(ids); val fixes = repository.fixes(ids); val fields = repository.fields()
        val sectorRules = repository.sectorRules()
        val units = distributions.map { unit ->
            val period = access.period(competence, unit.sectorId)
            val unitChoices = choices[unit.periodId].orEmpty()
            val rules = sectorRules.of(unit.sectorId, period.sector.name, competence)
            MonitoringUnitView(unit, period.sector, period.status.name == "CLOSED", MonitoringCalculations.progress(entries.filter { it.periodId == unit.periodId }.map { it.data }, fields, unit.quotas, rules), fixes.count { it.sectorId == unit.sectorId }, MonitoringCalculations.calculate(entries.filter { it.periodId == unit.periodId }.map { it.data }, fields, unitChoices.mapValues { it.value.questionKey }, mapOf(unit.sectorId to rules.profile)), unitChoices, rules)
        }
        return MonitoringSnapshot(units, entries, fixes, fields)
    }
}
