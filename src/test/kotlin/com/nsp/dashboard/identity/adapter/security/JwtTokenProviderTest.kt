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

    @Test fun `emite e valida access e refresh com jti e duracao corretos`() {
        val provider = provider()
        for (type in TokenType.entries) {
            val token = provider.issue("jwt@exemplo.test", type)
            val claims = assertNotNull(provider.parse(token.value, type))
            assertEquals("jwt@exemplo.test", claims.subject)
            assertEquals(type, claims.type)
            assertEquals(token.jti, claims.jti)
            assertEquals(now.plus(if (type == TokenType.ACCESS) Duration.ofMinutes(30) else Duration.ofDays(7)), token.expiresAt)
        }
    }

    @Test fun `rejeita tipo trocado nos dois sentidos`() {
        val provider = provider()
        assertNull(provider.parse(provider.issue("jwt@exemplo.test", TokenType.ACCESS).value, TokenType.REFRESH))
        assertNull(provider.parse(provider.issue("jwt@exemplo.test", TokenType.REFRESH).value, TokenType.ACCESS))
    }

    @Test fun `rejeita expirado inclusive na fronteira`() {
        val token = provider().issue("jwt@exemplo.test", TokenType.ACCESS)
        assertNull(provider(token.expiresAt).parse(token.value, TokenType.ACCESS))
    }

    @Test fun `rejeita adulterado malformado e assinado por outro segredo`() {
        val token = provider().issue("jwt@exemplo.test", TokenType.ACCESS).value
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
