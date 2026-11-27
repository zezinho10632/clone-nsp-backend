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
        val choices = repository.choices(ids)
        val restricted = distributions.filter(access::hygieneOnly).map { it.periodId }.toSet()
        val entries = repository.entries(ids).filter { it.periodId !in restricted || it.data.kind == "hygiene" }
        val allowedEntries = entries.map { it.id }.toSet()
        val fixes = repository.fixes(ids).filter { fix -> distributions.none { it.sectorId == fix.sectorId && it.periodId in restricted } || fix.entryId in allowedEntries }
        val fields = repository.fields()
        val sectorRules = repository.sectorRules()
        val units = distributions.map { unit ->
            val period = access.period(competence, unit.sectorId)
            val unitChoices = choices[unit.periodId].orEmpty()
            val rules = sectorRules.of(unit.sectorId, period.sector.name, competence)
            MonitoringUnitView(unit, period.sector, period.status.name == "CLOSED", MonitoringCalculations.progress(entries.filter { it.periodId == unit.periodId }.map { it.data }, fields, unit.quotas, rules), fixes.count { it.sectorId == unit.sectorId }, MonitoringCalculations.calculate(entries.filter { it.periodId == unit.periodId }.map { it.data }, fields, unitChoices.mapValues { it.value.questionKey }, mapOf(unit.sectorId to rules.profile)), unitChoices, rules)
        }
        val scopedUnits = units.map { unit ->
            if (!access.hygieneOnly(unit.distribution)) unit else {
                val hygiene = unit.progress.metas.filterKeys { it == "05" }
                unit.copy(hygieneOnly = true, choices = unit.choices.filterKeys { it == "05" },
                    progress = MonitoringProgress(hygiene, hygiene.values.sumOf { minOf(it.done, it.quota) }, hygiene.values.sumOf { it.quota }))
            }
        }
        return MonitoringSnapshot(scopedUnits, entries, fixes, fields)
    }
}
