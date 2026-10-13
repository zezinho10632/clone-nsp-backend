package com.nsp.dashboard.identity.adapter.security

import com.nsp.dashboard.identity.usecase.port.IssuedToken
import com.nsp.dashboard.identity.usecase.port.TokenClaims
import com.nsp.dashboard.identity.usecase.port.TokenProviderPort
import com.nsp.dashboard.identity.usecase.port.TokenType
import io.jsonwebtoken.JwtException
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.security.Keys
import java.time.Clock
import java.time.Duration
import java.util.Date
import java.util.UUID
import javax.crypto.SecretKey

/**
 * JWT HS512 com as claims observadas: `{sub: email, typ, jti, iat, exp}`.
 *
 * A validade é curta por decisão do plano (§1.3) — a do serviço analisado era
 * muito longa, e isso não é copiado.
 */
class JwtTokenProvider(
    secret: String,
    private val accessTokenTtl: Duration,
    private val refreshTokenTtl: Duration,
    private val clock: Clock,
) : TokenProviderPort {

    private val key: SecretKey = secret.toByteArray(Charsets.UTF_8).let {
        require(it.size >= MIN_SECRET_BYTES) {
            "nsp.security.jwt-secret precisa de ao menos $MIN_SECRET_BYTES bytes para HS512 (tem ${it.size})"
        }
        Keys.hmacShaKeyFor(it)
    }

    override fun issue(subject: String, type: TokenType): IssuedToken {
        val now = clock.instant()
        val expiresAt = now.plus(
            when (type) {
                TokenType.ACCESS -> accessTokenTtl
                TokenType.REFRESH -> refreshTokenTtl
            },
        )
        val jti = UUID.randomUUID()
        val value = Jwts.builder()
            .subject(subject)
            .claim(TYPE_CLAIM, type.claim)
            .id(jti.toString())
            .issuedAt(Date.from(now))
            .expiration(Date.from(expiresAt))
            .signWith(key, Jwts.SIG.HS512)
            .compact()
        return IssuedToken(value = value, jti = jti, expiresAt = expiresAt)
    }

    override fun parse(token: String, expected: TokenType): TokenClaims? =
        try {
            val claims = Jwts.parser()
                .verifyWith(key)
                .clock { Date.from(clock.instant()) }
                .build()
                .parseSignedClaims(token)
                .payload
            val subject = claims.subject
            val jti = claims.id
            val expiresAt = claims.expiration?.toInstant()
            // JWT exige now < exp; jjwt também aceita o instante exato de expiração.
            if (expiresAt == null || !clock.instant().isBefore(expiresAt) || subject.isNullOrBlank() || jti.isNullOrBlank() || claims[TYPE_CLAIM] != expected.claim) {
                null
            } else {
                TokenClaims(subject = subject, type = expected, jti = UUID.fromString(jti))
            }
        } catch (_: JwtException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    private companion object {
        const val TYPE_CLAIM = "typ"
        const val MIN_SECRET_BYTES = 64
    }
}
