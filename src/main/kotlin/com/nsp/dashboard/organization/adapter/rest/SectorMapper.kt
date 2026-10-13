package com.nsp.dashboard.organization.adapter.rest

import com.nsp.dashboard.organization.domain.Sector
import com.nsp.dashboard.organization.adapter.rest.request.*
import com.nsp.dashboard.organization.adapter.rest.response.SectorResponse
import com.nsp.dashboard.organization.usecase.command.*
import java.util.UUID

object SectorMapper {
    fun toInput(r: CreateSectorRequest) = CreateSectorInput(r.name)
    fun toInput(id: UUID, r: UpdateSectorRequest) = UpdateSectorInput(id, r.name, r.active)
    fun toResponse(v: Sector) = SectorResponse(v.id, v.name, v.active, v.createdAt, v.updatedAt, v.createdBy)
}
