package com.nsp.dashboard.identity.usecase.port

import com.nsp.dashboard.identity.domain.Role
import java.util.UUID

interface ScreenAccessRepositoryPort {
    fun roleAccess(role: Role): Map<String, Boolean>
    fun userAccess(userId: UUID): Map<String, Boolean>
    fun saveRole(role: Role, screen: String, allowed: Boolean)
    /** Null removes the row, restoring inheritance. */
    fun saveUser(userId: UUID, screen: String, allowed: Boolean?)
}
