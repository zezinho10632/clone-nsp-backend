package com.nsp.dashboard.identity.adapter.persistence

import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Test
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** V33: quem estava logado continua logado (uma sessão por refresh vivo); refresh morto fica sem sessão. Dados fictícios. */
@Testcontainers
class UserSessionsMigrationTest {
    companion object {
        @Container
        @JvmStatic
        val postgres = PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"))
    }

    @Test
    fun `V33 cria uma sessao por refresh vivo sem aparelho e libera SESSION_REVOKE na auditoria`() {
        val dataSource = DriverManagerDataSource(postgres.jdbcUrl, postgres.username, postgres.password)
        Flyway.configure().dataSource(dataSource).target("32").load().migrate()
        val jdbc = JdbcTemplate(dataSource)
        val user = UUID.randomUUID()
        jdbc.update(
            "INSERT INTO users (id, name, email, password_hash, role, active, created_at, updated_at) VALUES (?, 'Pessoa Fictícia', 'pessoa@exemplo.test', 'hash', 'MANAGER', true, now(), now())",
            user,
        )
        val live = UUID.randomUUID(); val otherLive = UUID.randomUUID(); val revoked = UUID.randomUUID(); val expired = UUID.randomUUID()
        fun token(jti: UUID, expires: String, isRevoked: Boolean, created: String) = jdbc.update(
            "INSERT INTO refresh_tokens (jti, user_id, expires_at, revoked, created_at) VALUES (?, ?, now() + ?::interval, ?, now() + ?::interval)",
            jti, user, expires, isRevoked, created,
        )
        token(live, "5 days", false, "-2 days")
        token(otherLive, "7 days", false, "-1 minute")
        token(revoked, "5 days", true, "-2 days")
        token(expired, "-1 hour", false, "-8 days")
        fun auditSessionRevoke() = jdbc.update(
            "INSERT INTO audit_logs (id, user_id, user_email, user_name, action, resource, details, created_at) VALUES (?, ?, 'pessoa@exemplo.test', 'Pessoa Fictícia', 'SESSION_REVOKE', 'Session', 'Encerrou sessão', now())",
            UUID.randomUUID(), user,
        )
        assertFailsWith<Exception> { auditSessionRevoke() }

        val flyway = Flyway.configure().dataSource(dataSource).target("33").load()
        flyway.migrate()
        assertEquals("33", flyway.info().current().version.version)

        assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM user_sessions", Int::class.java))
        for (jti in listOf(live, otherLive)) {
            val row = jdbc.queryForMap(
                """SELECT s.user_id, s.device_id, s.user_agent, s.ip, s.revoked_at,
                          s.created_at = t.created_at AS same_start, s.last_seen_at = t.created_at AS same_seen,
                          s.idle_expires_at = t.expires_at AS same_idle,
                          s.absolute_expires_at = t.created_at + interval '30 days' AS ceiling
                   FROM refresh_tokens t JOIN user_sessions s ON s.id = t.session_id WHERE t.jti = ?""",
                jti,
            )
            assertEquals(user, row["user_id"])
            listOf("device_id", "user_agent", "ip", "revoked_at").forEach { assertNull(row[it], it) }
            listOf("same_start", "same_seen", "same_idle", "ceiling").forEach { assertEquals(true, row[it], it) }
        }
        // Cada refresh vivo tem a sua sessão; os mortos ficam sem.
        assertEquals(2, jdbc.queryForObject("SELECT count(DISTINCT session_id) FROM refresh_tokens WHERE session_id IS NOT NULL", Int::class.java))
        assertTrue(jdbc.queryForList("SELECT session_id FROM refresh_tokens WHERE jti IN (?, ?)", revoked, expired).all { it["session_id"] == null })
        assertEquals(1, auditSessionRevoke())
        // Apagar o usuário leva sessões e refresh junto (os testes e a limpeza de contas dependem disso).
        jdbc.update("DELETE FROM users WHERE id = ?", user)
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM user_sessions", Int::class.java))
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM refresh_tokens", Int::class.java))
    }
}
