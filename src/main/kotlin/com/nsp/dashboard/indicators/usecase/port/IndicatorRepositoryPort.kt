package com.nsp.dashboard.indicators.usecase.port

import com.nsp.dashboard.indicators.domain.*
import java.util.UUID

interface IndicatorRepositoryPort {
    fun isMonitoringOwned(periodId: UUID): Boolean = false
    fun markMonitoringOwned(periodId: UUID, author: UUID, at: java.time.Instant) { error("Adaptador deve registrar a origem") }
    fun findById(kind: IndicatorKind, id: UUID): IndicatorRecord?
    fun findByPeriod(kind: IndicatorKind, periodId: UUID): IndicatorRecord?
    fun findByPeriods(kind: IndicatorKind, periodIds: List<UUID>): List<IndicatorRecord>
    fun findAll(kind: IndicatorKind): List<IndicatorRecord>
    fun insert(kind: IndicatorKind, record: IndicatorRecord): Boolean
    fun update(kind: IndicatorKind, record: IndicatorRecord)
    fun delete(kind: IndicatorKind, id: UUID)
}
