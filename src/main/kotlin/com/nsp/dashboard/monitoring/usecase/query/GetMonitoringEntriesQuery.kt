package com.nsp.dashboard.monitoring.usecase.query

import com.nsp.dashboard.monitoring.usecase.authorization.MonitoringAccessPolicy
import org.springframework.stereotype.Component
import java.util.UUID
@Component
class GetMonitoringEntriesQuery(private val snapshot: ReadMonitoringSnapshotQuery, private val access: MonitoringAccessPolicy) {
    fun execute(competence: String, sectorId: UUID, kind: String? = null): MonitoringUnitEntries {
        kind?.let { access.requireKind(access.unit(competence, sectorId), it) }
        val data = snapshot.execute(competence, sectorId)
        val users = data.entries.flatMap { listOf(it.createdBy, it.updatedBy) } + data.units.map { it.distribution.responsible }
        return MonitoringUnitEntries(data.units.single(), users.associate { it.id to it.name } + data.fixes.associate { it.userId to it.userName }, data.entries, data.fixes)
    }
}
