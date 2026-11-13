package com.nsp.dashboard.identity.adapter.security

import com.nsp.dashboard.identity.domain.*
import com.nsp.dashboard.identity.usecase.authorization.AuthenticatedUser
import com.nsp.dashboard.identity.usecase.port.*
import com.nsp.dashboard.identity.usecase.query.ResolveScreenAccessQuery
import com.nsp.dashboard.identity.usecase.FakeScreenAccess
import io.mockk.*
import org.junit.jupiter.api.Test
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.security.core.context.SecurityContextHolder
import java.time.Instant
import java.util.UUID
import kotlin.test.*

class ScreenAccessAuthenticationTest {
    @Test fun `mesmo token ganha e perde autoridades e telas na proxima requisicao`() {
        val user = User.create("Pessoa Fictícia", "pessoa@exemplo.test", "hash", Role.MANAGER, null, Instant.now())
        val users = mockk<UserRepositoryPort> { every { findByEmail(user.email) } returns user }
        val session = UserSession.open(UUID.randomUUID(), user.id, ClientDevice.UNKNOWN, Instant.now(), Instant.now().plusSeconds(600), Instant.now().plusSeconds(6000))
        val sessions = mockk<UserSessionRepositoryPort> { every { findById(session.id) } returns session }
        val tokens = mockk<TokenProviderPort> { every { parse("ficticio", TokenType.ACCESS) } returns TokenClaims(user.email, TokenType.ACCESS, UUID.randomUUID(), session.id) }
        val permissions = mockk<PermissionRepositoryPort> { every { findNamesByRole(Role.MANAGER) } returns setOf("CUSTOM") }
        val access = FakeScreenAccess()
        val filter = JwtAuthenticationFilter(tokens, users, ResolveScreenAccessQuery(access, permissions), sessions, java.time.Clock.systemUTC())
        fun request(): AuthenticatedUser {
            SecurityContextHolder.clearContext()
            val request = MockHttpServletRequest().also { it.addHeader("Authorization", "Bearer ficticio") }
            filter.doFilter(request, MockHttpServletResponse()) { _, _ -> }
            val auth = requireNotNull(SecurityContextHolder.getContext().authentication)
            val principal = auth.principal as AuthenticatedUser
            assertEquals(principal.permissions, auth.authorities.map { it.authority }.toSet())
            return principal
        }
        try {
            assertFalse(request().has("XRAY_MANAGE"))
            access.saveUser(user.id, "raio-x", true)
            assertTrue(request().has("XRAY_MANAGE")); assertTrue("raio-x" in request().screens)
            access.saveUser(user.id, "raio-x", false)
            assertFalse(request().has("XRAY_MANAGE"))
        } finally { SecurityContextHolder.clearContext() }
    }
}
