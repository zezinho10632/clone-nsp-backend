package com.nsp.dashboard.birth.usecase.authorization

import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.identity.usecase.authorization.AuthenticatedUser
import com.nsp.dashboard.shared.domain.AccessDeniedException
import org.springframework.stereotype.Component

@Component
class BirthAccessPolicy(private val current: CurrentUserProvider) {
    fun requireChecklist() = require("BIRTH_CHECKLIST")
    fun requireCentral() = require("BIRTH_CENTRAL_VIEW")
    /** Apagar mês pela tela: só o administrador tem (V36). */
    fun requireMonthDelete() = require("BIRTH_MONTH_DELETE")
    fun requireImport() = current.require().also {
        if (!it.has("BIRTH_CENTRAL_VIEW") && !it.has("MONITORING_DISTRIBUTION_MANAGE"))
            throw AccessDeniedException("BIRTH_CENTRAL_VIEW ou MONITORING_DISTRIBUTION_MANAGE")
    }
    private fun require(permission: String) = current.require().also { if (!it.has(permission)) throw AccessDeniedException(permission) }
    fun visible(user: AuthenticatedUser, owner: java.util.UUID?) = user.has("BIRTH_CENTRAL_VIEW") || user.id == owner
}
