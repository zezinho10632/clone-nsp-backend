package com.nsp.dashboard.identity.usecase.query

import com.nsp.dashboard.identity.domain.ScreenCatalog
import com.nsp.dashboard.identity.usecase.authorization.ScreenAccessAuthorization
import org.springframework.stereotype.Component

@Component
class ListAccessScreensQuery(private val authorization: ScreenAccessAuthorization) {
    fun execute() = authorization.requireAdmin().let { ScreenCatalog.screens }
}
