package com.nsp.dashboard.xray.usecase.authorization

import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.shared.domain.AccessDeniedException
import org.springframework.stereotype.Component

@Component
class XrayAccessPolicy(private val current: CurrentUserProvider) {
    fun requireAdmin() = current.require().also {
        if (it.role != Role.ADMIN || !it.has("AUDIT_LOG_VIEW") || !it.has("XRAY_MANAGE")) throw AccessDeniedException()
    }
}
