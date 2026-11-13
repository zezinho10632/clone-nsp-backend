package com.nsp.dashboard.identity.adapter.persistence

import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Test
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.utility.DockerImageName
import java.sql.Timestamp
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

/** V34: os refresh já trocados ganham a hora da troca; os que só foram invalidados ficam sem. Dados fictícios. */
@Testcontainers
class RefreshTokenReuseMigrationTest {
    companion object {
        @Container
        @JvmStatic
        val postgres = PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"))
    }

    @Test
    fun `V34 data a troca pelo refresh seguinte da sessao e libera o motivo TOKEN_REUSE`() {
        val dataSource = DriverManagerDataSource(postgres.jdbcUrl, postgres.username, postgres.password)
        Flyway.configure().dataSource(dataSource).target("33").load().migrate()
        val jdbc = JdbcTemplate(dataSource)
        val user = UUID.randomUUID()
        jdbc.update(
            "INSERT INTO users (id, name, email, password_hash, role, active, created_at, updated_at) VALUES (?, 'Pessoa Fictícia', 'pessoa@exemplo.test', 'hash', 'MANAGER', true, now(), now())",
            user,
        )
        fun session(): UUID = UUID.randomUUID().also {
            jdbc.update(
                "INSERT INTO user_sessions (id, user_id, created_at, last_seen_at, idle_expires_at, absolute_expires_at) VALUES (?, ?, now(), now(), now() + interval '7 days', now() + interval '30 days')",
                it, user,
            )
        }
        fun token(session: UUID?, created: String, revoked: Boolean): UUID = UUID.randomUUID().also {
            jdbc.update(
                "INSERT INTO refresh_tokens (jti, user_id, expires_at, revoked, created_at, session_id) VALUES (?, ?, now() + interval '7 days', ?, ?::timestamptz, ?)",
                it, user, revoked, created, session,
            )
        }
        // Sessão em uso: dois refresh já trocados e o que está em vigor.
        val inUse = session()
        val first = token(inUse, "2026-11-10 10:00:00+00", true)
        val second = token(inUse, "2026-11-10 10:30:00+00", true)
        val current = token(inUse, "2026-11-10 11:00:00+00", false)
        // Sessão encerrada: o último refresh foi invalidado com ela, não trocado.
        val closed = session()
        val closedFirst = token(closed, "2026-11-11 08:00:00+00", true)
        val closedLast = token(closed, "2026-11-11 08:30:00+00", true)
        // Anterior à V33: revogado, sem sessão.
        val legacy = token(null, "2026-11-01 09:00:00+00", true)
        fun markReuse() = jdbc.update("UPDATE user_sessions SET revoked_at = now(), revoke_reason = 'TOKEN_REUSE' WHERE id = ?", closed)
        assertFailsWith<Exception> { markReuse() }

        val flyway = Flyway.configure().dataSource(dataSource).target("34").load()
        flyway.migrate()
        assertEquals("34", flyway.info().current().version.version)

        fun rotatedAt(jti: UUID) = jdbc.queryForMap("SELECT rotated_at FROM refresh_tokens WHERE jti = ?", jti)["rotated_at"] as Timestamp?
        assertEquals(Timestamp.from(java.time.Instant.parse("2026-11-10T10:30:00Z")), rotatedAt(first))
        assertEquals(Timestamp.from(java.time.Instant.parse("2026-11-10T11:00:00Z")), rotatedAt(second))
        assertNull(rotatedAt(current))
        assertEquals(Timestamp.from(java.time.Instant.parse("2026-11-11T08:30:00Z")), rotatedAt(closedFirst))
        assertNull(rotatedAt(closedLast))
        assertNull(rotatedAt(legacy))
        // Nada mais mudou nos refresh.
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM refresh_tokens WHERE revoked = false", Int::class.java))
        assertEquals(1, markReuse())
        assertFailsWith<Exception> { jdbc.update("UPDATE user_sessions SET revoke_reason = 'OUTRO_MOTIVO' WHERE id = ?", closed) }
    }
}
