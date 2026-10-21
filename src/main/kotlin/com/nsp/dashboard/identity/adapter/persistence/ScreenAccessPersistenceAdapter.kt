package com.nsp.dashboard.identity.adapter.persistence

import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.port.ScreenAccessRepositoryPort
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class ScreenAccessPersistenceAdapter(private val jdbc: NamedParameterJdbcTemplate) : ScreenAccessRepositoryPort {
    override fun roleAccess(role: Role): Map<String, Boolean> = jdbc.query(
        "SELECT screen, allowed FROM role_screen_access WHERE role=:role", mapOf("role" to role.name)
    ) { row, _ -> row.getString("screen") to row.getBoolean("allowed") }.toMap()
    override fun userAccess(userId: UUID): Map<String, Boolean> = jdbc.query(
        "SELECT screen, allowed FROM user_screen_access WHERE user_id=:id", mapOf("id" to userId)
    ) { row, _ -> row.getString("screen") to row.getBoolean("allowed") }.toMap()
    override fun saveRole(role: Role, screen: String, allowed: Boolean) {
        jdbc.update("INSERT INTO role_screen_access(role,screen,allowed) VALUES (:role,:screen,:allowed) ON CONFLICT(role,screen) DO UPDATE SET allowed=excluded.allowed",
            mapOf("role" to role.name, "screen" to screen, "allowed" to allowed))
    }
    override fun saveUser(userId: UUID, screen: String, allowed: Boolean?) {
        val params = mapOf("id" to userId, "screen" to screen, "allowed" to allowed)
        if (allowed == null) jdbc.update("DELETE FROM user_screen_access WHERE user_id=:id AND screen=:screen", params)
        else jdbc.update("INSERT INTO user_screen_access(user_id,screen,allowed) VALUES (:id,:screen,:allowed) ON CONFLICT(user_id,screen) DO UPDATE SET allowed=excluded.allowed", params)
    }
}
