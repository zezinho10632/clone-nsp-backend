package com.nsp.dashboard.organization.adapter.rest

import com.nsp.dashboard.organization.domain.Classification
import com.nsp.dashboard.organization.adapter.rest.request.*
import com.nsp.dashboard.organization.adapter.rest.response.ClassificationResponse
import com.nsp.dashboard.organization.usecase.command.*
import java.util.UUID

object ClassificationMapper {
    fun toInput(r: CreateClassificationRequest) = CreateClassificationInput(r.name)
    fun toInput(id: UUID, r: UpdateClassificationRequest) = UpdateClassificationInput(id, r.name, r.active)
    fun toResponse(v: Classification) = ClassificationResponse(v.id, v.name, v.active, v.createdAt, v.updatedAt)
}
