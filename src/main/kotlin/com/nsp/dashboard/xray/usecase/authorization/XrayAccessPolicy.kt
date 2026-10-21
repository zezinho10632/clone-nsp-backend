package com.nsp.dashboard.xray.usecase.authorization

import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.shared.domain.AccessDeniedException
import org.springframework.stereotype.Component

@Component
class XrayAccessPolicy(private val current: CurrentUserProvider) {
    fun requireAccess() = current.require().also {
        if (!it.has("XRAY_MANAGE")) throw AccessDeniedException()
    }
}
