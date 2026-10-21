package com.nsp.dashboard.identity.usecase.authorization

import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.domain.ScreenCatalog
import com.nsp.dashboard.shared.domain.AccessDeniedException
import com.nsp.dashboard.shared.domain.ValidationException
import org.springframework.stereotype.Component

@Component
class ScreenAccessAuthorization(private val current: CurrentUserProvider) {
    fun requireAdmin() {
        if (current.require().role != Role.ADMIN) throw AccessDeniedException()
    }
    fun requireEditable(role: Role, screen: String) {
        if (role == Role.ADMIN) throw ValidationException("role", "Acesso de ADMIN não é editável")
        if (ScreenCatalog.require(screen).adminOnly) throw ValidationException("screen", "Tela exclusiva de ADMIN")
    }
}
