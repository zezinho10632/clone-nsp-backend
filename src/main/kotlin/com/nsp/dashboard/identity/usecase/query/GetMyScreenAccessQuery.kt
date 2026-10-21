package com.nsp.dashboard.identity.usecase.query

import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import org.springframework.stereotype.Component

@Component
class GetMyScreenAccessQuery(private val current: CurrentUserProvider) {
    fun execute(): Set<String> = current.require().screens
}
