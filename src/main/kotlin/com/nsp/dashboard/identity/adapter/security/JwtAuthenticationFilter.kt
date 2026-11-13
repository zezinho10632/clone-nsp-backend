package com.nsp.dashboard.identity.adapter.security

import com.nsp.dashboard.identity.usecase.authorization.AuthenticatedUser
import com.nsp.dashboard.identity.usecase.port.TokenProviderPort
import com.nsp.dashboard.identity.usecase.port.TokenType
import com.nsp.dashboard.identity.usecase.port.UserRepositoryPort
import com.nsp.dashboard.identity.usecase.port.UserSessionRepositoryPort
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpHeaders
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.web.filter.OncePerRequestFilter
import java.time.Clock

/**
 * Autentica a requisição pelo `Authorization: Bearer <access token>`.
 *
 * O usuário, as telas e as permissões efetivas são lidos do banco a cada requisição: uma
 * conta desativada, ou uma permissão revogada, deixa de valer na hora — não só
 * quando o token expira.
 *
 * O token precisa pertencer a uma sessão ativa (claim `sid`): sessão encerrada deixa de valer na requisição seguinte.
 * Token emitido antes de existir sessão não tem `sid` e é recusado — o navegador renova sozinho e recebe um com sessão.
 *
 * Token ausente ou inválido não interrompe a cadeia: a requisição segue
 * anônima e o `AuthenticationEntryPoint` responde 401 se a rota exigir login.
 */
class JwtAuthenticationFilter(
    private val tokenProvider: TokenProviderPort,
    private val users: UserRepositoryPort,
    private val access: com.nsp.dashboard.identity.usecase.query.ResolveScreenAccessQuery,
    private val sessions: UserSessionRepositoryPort,
    private val clock: Clock,
) : OncePerRequestFilter() {

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        authenticate(request)?.let { user ->
            val authorities = user.permissions.map(::SimpleGrantedAuthority)
            SecurityContextHolder.getContext().authentication =
                UsernamePasswordAuthenticationToken(user, null, authorities)
        }
        filterChain.doFilter(request, response)
    }

    private fun authenticate(request: HttpServletRequest): AuthenticatedUser? {
        val header = request.getHeader(HttpHeaders.AUTHORIZATION) ?: return null
        if (!header.startsWith(BEARER_PREFIX, ignoreCase = true)) return null

        val claims = tokenProvider.parse(header.substring(BEARER_PREFIX.length).trim(), TokenType.ACCESS) ?: return null
        val user = users.findByEmail(claims.subject)?.takeIf { it.active } ?: return null
        val session = claims.sessionId?.let(sessions::findById)
            ?.takeIf { it.userId == user.id && it.isActiveAt(clock.instant()) } ?: return null
        val resolved = access.execute(user.id, user.role)
        return AuthenticatedUser(
            id = user.id,
            email = user.email,
            name = user.name,
            role = user.role,
            permissions = resolved.permissions,
            screens = resolved.screens,
            sessionId = session.id,
        )
    }

    private companion object {
        const val BEARER_PREFIX = "Bearer "
    }
}
