package com.nsp.dashboard.organization.adapter.rest

import com.nsp.dashboard.organization.domain.ProfessionalCategory
import com.nsp.dashboard.organization.adapter.rest.request.*
import com.nsp.dashboard.organization.adapter.rest.response.ProfessionalCategoryResponse
import com.nsp.dashboard.organization.usecase.command.*
import java.util.UUID

object ProfessionalCategoryMapper {
    fun toInput(r: CreateProfessionalCategoryRequest) = CreateProfessionalCategoryInput(r.name)
    fun toInput(id: UUID, r: UpdateProfessionalCategoryRequest) = UpdateProfessionalCategoryInput(id, r.name, r.active)
    fun toResponse(v: ProfessionalCategory) = ProfessionalCategoryResponse(v.id, v.name, v.active, v.createdAt, v.updatedAt)
}
