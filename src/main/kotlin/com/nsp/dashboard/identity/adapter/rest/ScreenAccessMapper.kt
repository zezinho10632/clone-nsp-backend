package com.nsp.dashboard.identity.adapter.rest

import com.nsp.dashboard.identity.domain.AccessScreen
import com.nsp.dashboard.identity.usecase.query.RoleScreenAccess
import com.nsp.dashboard.identity.usecase.query.UserScreenAccess
import com.nsp.dashboard.identity.adapter.rest.response.*

object ScreenAccessMapper {
    fun toResponse(screen: AccessScreen) = ScreenResponse(screen.key, screen.name, screen.system, screen.adminOnly)
    fun toResponse(access: RoleScreenAccess) = RoleScreenAccessResponse(access.role, access.screens)
    fun toResponse(access: UserScreenAccess) = UserScreenAccessResponse(access.screen, access.inherited, access.override, access.effective)
}
