package com.nsp.dashboard.surgery.usecase.authorization

import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.identity.usecase.authorization.AuthenticatedUser
import com.nsp.dashboard.shared.domain.AccessDeniedException
import org.springframework.stereotype.Component

@Component
class SurgeryAccessPolicy(private val current: CurrentUserProvider) {
    fun requireChecklist() = require("SURGERY_CHECKLIST")
    fun requireCentral() = require("SURGERY_CENTRAL_VIEW")
    private fun require(permission: String) = current.require().also { if (!it.has(permission)) throw AccessDeniedException(permission) }
    fun visible(user: AuthenticatedUser, owner: java.util.UUID?) = user.has("SURGERY_CENTRAL_VIEW") || user.id == owner
}
