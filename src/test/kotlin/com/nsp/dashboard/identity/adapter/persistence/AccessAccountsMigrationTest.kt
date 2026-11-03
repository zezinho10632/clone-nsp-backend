package com.nsp.dashboard.identity.adapter.persistence

import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.domain.policy.ScreenAccessPolicy
import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Test
import org.springframework.core.io.ClassPathResource
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.springframework.jdbc.datasource.init.ScriptUtils
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Testcontainers
class AccessAccountsMigrationTest {
    companion object {
        @Container
        @JvmStatic
        val postgres = PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"))
    }

    @Test
    fun `V19 cria contas e reaplicacao por email preserva ids sem duplicar nem liberar outras telas`() {
        val dataSource = DriverManagerDataSource(postgres.jdbcUrl, postgres.username, postgres.password)
        val flyway = Flyway.configure().dataSource(dataSource).target("19").load()
        flyway.migrate()
        assertEquals("19", flyway.info().current().version.version)
        val jdbc = JdbcTemplate(dataSource)
        val accounts = mapOf(
            "assistente.bot@nsp.local" to Triple("13efa730-3d29-4a5c-ad15-499229e41d16", "Assistente (bot do grupo)", "COLLABORATOR"),
            "zezinho@nsp.local" to Triple("5d5af38d-d0ab-4f5d-97ec-27f0e5a85c6d", "Zezinho (admin)", "ADMIN")
        )
        fun verify(expectedIds: Map<String, String>) {
            accounts.forEach { (email, expected) ->
                val rows = jdbc.queryForList("SELECT id, name, role, active, created_at, updated_at, created_by FROM users WHERE email = ?", email)
                assertEquals(1, rows.size)
                val row = rows.single()
                assertEquals(expectedIds.getValue(email), row["id"].toString())
                assertEquals(expected.second, row["name"])
                assertEquals(expected.third, row["role"])
                assertEquals(true, row["active"])
                assertNotNull(row["created_at"])
                assertNotNull(row["updated_at"])
                assertNull(row["created_by"])
            }
            val inherited = jdbc.query("SELECT screen, allowed FROM role_screen_access WHERE role = 'COLLABORATOR'") { rs, _ ->
                rs.getString("screen") to rs.getBoolean("allowed")
            }.toMap()
            val overrides = jdbc.query("""
                SELECT screen, allowed FROM user_screen_access
                WHERE user_id = (SELECT id FROM users WHERE email = 'assistente.bot@nsp.local')
            """) { rs, _ -> rs.getString("screen") to rs.getBoolean("allowed") }.toMap()
            assertTrue(overrides.getValue("distribuicao"))
            assertEquals(setOf("distribuicao"), overrides.filterValues { it }.keys)
            assertEquals(setOf("distribuicao"), ScreenAccessPolicy.screens(Role.COLLABORATOR, inherited, overrides))
        }
        verify(accounts.mapValues { it.value.first })

        // Simula e-mails existentes com outros ids, inativos e com acesso extra.
        jdbc.update("DELETE FROM user_screen_access WHERE user_id IN (SELECT id FROM users WHERE email IN (?, ?))", *accounts.keys.toTypedArray())
        val existingIds = accounts.mapValues { UUID.randomUUID().toString() }
        existingIds.forEach { (email, id) ->
            jdbc.update("UPDATE users SET id = ?::uuid, active = false WHERE email = ?", id, email)
        }
        jdbc.update("INSERT INTO user_screen_access VALUES (?::uuid, 'dashboard', true)", existingIds.getValue("assistente.bot@nsp.local"))
        repeat(2) {
            dataSource.connection.use { connection ->
                ScriptUtils.executeSqlScript(connection, ClassPathResource("db/migration/V19__access_accounts.sql"))
            }
            verify(existingIds)
        }
    }
}
