package com.nsp.dashboard.organization.adapter.rest

import com.nsp.dashboard.organization.adapter.rest.request.*
import com.nsp.dashboard.organization.adapter.rest.response.*
import com.nsp.dashboard.organization.domain.*
import com.nsp.dashboard.organization.usecase.command.*
import com.nsp.dashboard.organization.usecase.query.PeriodsPage
import java.util.UUID

object PeriodMapper {
    fun toInput(r: CreatePeriodsRequest) = CreatePeriodsInput(r.years, r.sectorIds, r.startMonth, r.endMonth)
    fun toInput(id: UUID, r: UpdatePeriodStatusRequest) = UpdatePeriodStatusInput(id, PeriodStatus.valueOf(r.status))
    fun toResponse(p: Period, sectorName: String? = null) = PeriodResponse(p.id, p.sectorId, p.month, p.year, p.active, p.status, p.createdAt, p.updatedAt, sectorName)
    fun toResponse(r: CreatePeriodsResult) = CreatePeriodsResponse(r.created, r.ignored, r.failed, r.years, r.sectors, r.createdIds)
    fun toResponse(r: PeriodsPage): PeriodsResponse {
        val page = r.page
        if (r.flat) return PeriodsResponse("FLAT", page.content.map { toResponse(it) }, emptyList(), emptyList(),
            page.number, page.size, page.totalElements, page.totalPages, page.isFirst, page.isLast)
        val sectors = page.content.groupBy { it.sectorId }.map { (id, periods) ->
            PeriodSectorResponse(id, r.sectorNames.getValue(id), periods.groupBy { it.year }.toSortedMap(compareByDescending { it }).map { (year, values) ->
                PeriodYearResponse(year, values.sortedBy { it.month }.map { toResponse(it) })
            })
        }
        return PeriodsResponse("GROUPED_BY_SECTOR", emptyList(), emptyList(), sectors, page.number, page.size, page.totalElements, page.totalPages, page.isFirst, page.isLast)
    }
}
