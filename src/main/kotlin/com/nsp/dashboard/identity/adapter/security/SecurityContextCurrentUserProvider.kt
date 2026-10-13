package com.nsp.dashboard.identity.adapter.security

import com.nsp.dashboard.identity.usecase.authorization.AuthenticatedUser
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.shared.domain.AuthenticationFailedException
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Component

@Component
class SecurityContextCurrentUserProvider : CurrentUserProvider {

    override fun require(): AuthenticatedUser = find() ?: throw AuthenticationFailedException()

    override fun find(): AuthenticatedUser? =
        SecurityContextHolder.getContext().authentication?.principal as? AuthenticatedUser
}
