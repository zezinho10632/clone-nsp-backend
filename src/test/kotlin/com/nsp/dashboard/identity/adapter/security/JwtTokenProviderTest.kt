package com.nsp.dashboard.identity.adapter.security

import com.nsp.dashboard.identity.usecase.port.TokenType
import org.junit.jupiter.api.Test
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.security.Keys
import java.util.UUID
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.*

class JwtTokenProviderTest {
    private val now = Instant.parse("2026-01-01T00:00:00Z")
    private fun provider(at: Instant = now, secret: String = "s".repeat(64)) = JwtTokenProvider(
        secret, Duration.ofMinutes(30), Duration.ofDays(7), Clock.fixed(at, ZoneOffset.UTC),
    )

    private val sid = UUID.randomUUID()

    @Test fun `emite e valida access e refresh com jti sessao e duracao corretos`() {
        val provider = provider()
        for (type in TokenType.entries) {
            val token = provider.issue("jwt@exemplo.test", type, sid)
            val claims = assertNotNull(provider.parse(token.value, type))
            assertEquals(sid, claims.sessionId)
            assertEquals("jwt@exemplo.test", claims.subject)
            assertEquals(type, claims.type)
            assertEquals(token.jti, claims.jti)
            assertEquals(now.plus(if (type == TokenType.ACCESS) Duration.ofMinutes(30) else Duration.ofDays(7)), token.expiresAt)
        }
    }

    @Test fun `validade nunca passa do teto da sessao`() {
        val provider = provider()
        // Teto antes da validade do tipo: vale o teto. Teto depois: vale a validade do tipo.
        val near = now.plus(Duration.ofDays(2))
        assertEquals(near, provider.issue("jwt@exemplo.test", TokenType.REFRESH, sid, near).expiresAt)
        assertEquals(now.plus(Duration.ofMinutes(30)), provider.issue("jwt@exemplo.test", TokenType.ACCESS, sid, near).expiresAt)
        assertEquals(now.plus(Duration.ofDays(7)), provider.issue("jwt@exemplo.test", TokenType.REFRESH, sid, now.plus(Duration.ofDays(30))).expiresAt)
        val capped = provider.issue("jwt@exemplo.test", TokenType.REFRESH, sid, near)
        assertNotNull(provider(near.minusSeconds(1)).parse(capped.value, TokenType.REFRESH))
        assertNull(provider(near).parse(capped.value, TokenType.REFRESH))
    }

    @Test fun `token antigo sem sessao e lido com sessionId nulo`() {
        val legacy = Jwts.builder().subject("jwt@exemplo.test").id(UUID.randomUUID().toString()).claim("typ", "access")
            .expiration(java.util.Date.from(now.plusSeconds(60)))
            .signWith(Keys.hmacShaKeyFor("s".repeat(64).toByteArray()), Jwts.SIG.HS512).compact()
        assertNull(assertNotNull(provider().parse(legacy, TokenType.ACCESS)).sessionId)
    }

    @Test fun `rejeita tipo trocado nos dois sentidos`() {
        val provider = provider()
        assertNull(provider.parse(provider.issue("jwt@exemplo.test", TokenType.ACCESS, sid).value, TokenType.REFRESH))
        assertNull(provider.parse(provider.issue("jwt@exemplo.test", TokenType.REFRESH, sid).value, TokenType.ACCESS))
    }

    @Test fun `rejeita expirado inclusive na fronteira`() {
        val token = provider().issue("jwt@exemplo.test", TokenType.ACCESS, sid)
        assertNull(provider(token.expiresAt).parse(token.value, TokenType.ACCESS))
    }

    @Test fun `rejeita adulterado malformado e assinado por outro segredo`() {
        val token = provider().issue("jwt@exemplo.test", TokenType.ACCESS, sid).value
        val parts = token.split('.').toMutableList()
        parts[1] = (if (parts[1][0] == 'A') "B" else "A") + parts[1].drop(1)
        assertNull(provider().parse(parts.joinToString("."), TokenType.ACCESS))
        assertNull(provider().parse("invalido", TokenType.ACCESS))
        assertNull(provider(secret = "x".repeat(64)).parse(token, TokenType.ACCESS))
        val noExpiry = Jwts.builder().subject("jwt@exemplo.test").id(UUID.randomUUID().toString())
            .claim("typ", "access").signWith(Keys.hmacShaKeyFor("s".repeat(64).toByteArray()), Jwts.SIG.HS512).compact()
        assertNull(provider().parse(noExpiry, TokenType.ACCESS))
    }

    @Test fun `rejeita segredo curto antes de emitir`() {
        assertFailsWith<IllegalArgumentException> { provider(secret = "s".repeat(63)) }
    }
}
