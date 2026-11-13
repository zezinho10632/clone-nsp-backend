package com.nsp.dashboard.identity.usecase

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.AuditSubject
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.identity.domain.ClientDevice
import com.nsp.dashboard.identity.domain.RefreshReusePolicy
import com.nsp.dashboard.identity.domain.RefreshToken
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.domain.SessionRevokeReason
import com.nsp.dashboard.identity.domain.User
import com.nsp.dashboard.identity.domain.UserSession
import com.nsp.dashboard.identity.usecase.authorization.AuthenticatedUser
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.identity.usecase.command.RefreshReuseDetector
import com.nsp.dashboard.identity.usecase.command.RevokeOtherOwnSessionsUseCase
import com.nsp.dashboard.identity.usecase.command.RevokeOwnSessionUseCase
import com.nsp.dashboard.identity.usecase.command.RevokeSessionUseCase
import com.nsp.dashboard.identity.usecase.command.RevokeUserSessionsUseCase
import com.nsp.dashboard.identity.usecase.command.SessionCloser
import com.nsp.dashboard.identity.usecase.command.SignOutUseCase
import com.nsp.dashboard.identity.usecase.port.RefreshTokenRepositoryPort
import com.nsp.dashboard.identity.usecase.port.TokenClaims
import com.nsp.dashboard.identity.usecase.port.TokenProviderPort
import com.nsp.dashboard.identity.usecase.port.TokenType
import com.nsp.dashboard.identity.usecase.port.UserRepositoryPort
import com.nsp.dashboard.identity.usecase.port.UserSessionRepositoryPort
import com.nsp.dashboard.identity.usecase.query.ListMySessionsQuery
import com.nsp.dashboard.identity.usecase.query.ListSessionsQuery
import com.nsp.dashboard.shared.domain.AccessDeniedException
import com.nsp.dashboard.shared.domain.NotFoundException
import io.mockk.*
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.*

/** Dispositivos conectados: quem vê e quem encerra o quê. Dados fictícios. */
class SessionUseCasesTest {
    private val now = Instant.parse("2026-01-01T00:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private val audit = mockk<RegisterAuditEntryUseCase>(relaxed = true)
    private val users = mockk<UserRepositoryPort>()
    private val sessions = mockk<UserSessionRepositoryPort>()
    private val closer = mockk<SessionCloser>()
    private val current = mockk<CurrentUserProvider>()
    private val tablet = ClientDevice("tablet-ficticio-01", "Mozilla/5.0 (Linux; Android 14; SM-X210) AppleWebKit/537.36 Chrome/141.0.0.0 Safari/537.36", "203.0.113.7")

    private fun user(role: Role, name: String = "Pessoa $role") =
        User.create(name, "${UUID.randomUUID()}@exemplo.test", "hash", role, null, now).also { every { users.findById(it.id) } returns it }
    private fun session(owner: User) =
        UserSession.open(UUID.randomUUID(), owner.id, tablet, now, now.plusSeconds(600), now.plusSeconds(6000)).also { every { sessions.findById(it.id) } returns it }
    private fun signedIn(user: User, here: UserSession? = null) {
        every { current.require() } returns AuthenticatedUser(user.id, user.email, user.name, user.role, setOf("USER_UPDATE"), sessionId = here?.id)
    }
    private fun revoked(text: String) = RegisterAuditEntryInput(AuditAction.SESSION_REVOKE, "Session", text)

    @Test fun `SignOutUseCase encerra a sessao do refresh em vigor e ignora refresh invalido trocado ou sem sessao`() {
        val person = user(Role.COLLABORATOR); val here = session(person)
        val tokens = mockk<TokenProviderPort>(); val refresh = mockk<RefreshTokenRepositoryPort>()
        val stored = RefreshToken(UUID.randomUUID(), person.id, now.plusSeconds(60), createdAt = now, sessionId = here.id)
        every { tokens.parse("em-vigor", TokenType.REFRESH) } returns TokenClaims(person.email, TokenType.REFRESH, stored.jti, here.id)
        every { tokens.parse("invalido", TokenType.REFRESH) } returns null
        every { refresh.findByJti(stored.jti) } returns stored
        every { closer.close(here, person.id, SessionRevokeReason.SIGN_OUT) } just Runs
        val usecase = SignOutUseCase(tokens, refresh, sessions, closer, clock)
        usecase.execute("em-vigor")
        verify(exactly = 1) { closer.close(here, person.id, SessionRevokeReason.SIGN_OUT) }
        // Nada disto é erro para quem está saindo, e nada disto encerra sessão.
        usecase.execute("invalido")
        stored.rotate(now)
        usecase.execute("em-vigor")
        every { refresh.findByJti(stored.jti) } returns RefreshToken(stored.jti, person.id, now.plusSeconds(60), createdAt = now)
        usecase.execute("em-vigor")
        every { refresh.findByJti(stored.jti) } returns null
        usecase.execute("em-vigor")
        verify(exactly = 1) { closer.close(any(), any(), any()) }
        verify(exactly = 0) { audit.execute(any()) }
    }

    @Test fun `RevokeOwnSessionUseCase encerra outro aparelho da propria pessoa com auditoria e nao alcanca sessao alheia`() {
        val person = user(Role.COLLABORATOR); val here = session(person); val other = session(person)
        val stranger = session(user(Role.COLLABORATOR))
        signedIn(person, here)
        every { closer.close(any(), any(), any()) } just Runs
        val usecase = RevokeOwnSessionUseCase(sessions, closer, current, audit)
        usecase.execute(other.id)
        verify(exactly = 1) { closer.close(other, person.id, SessionRevokeReason.REVOKED_BY_USER) }
        verify(exactly = 1) { audit.execute(revoked("Encerrou a própria sessão em outro aparelho: Chrome · tablet Android")) }
        // A própria sessão por esta rota é um "Sair": sem auditoria.
        usecase.execute(here.id)
        verify(exactly = 1) { closer.close(here, person.id, SessionRevokeReason.SIGN_OUT) }
        // Sessão de outra pessoa e sessão inexistente respondem igual.
        assertFailsWith<NotFoundException> { usecase.execute(stranger.id) }
        every { sessions.findById(any()) } returns null
        assertFailsWith<NotFoundException> { usecase.execute(UUID.randomUUID()) }
        verify(exactly = 2) { closer.close(any(), any(), any()) }
        verify(exactly = 1) { audit.execute(any()) }
    }

    @Test fun `RevokeOtherOwnSessionsUseCase mantem este aparelho e so audita quando encerrou algum`() {
        val person = user(Role.MANAGER); val here = session(person); val other = session(person)
        signedIn(person, here)
        every { closer.closeAllOfUser(person.id, person.id, SessionRevokeReason.REVOKED_BY_USER, here.id) } returns listOf(other) andThen emptyList()
        val usecase = RevokeOtherOwnSessionsUseCase(closer, current, audit)
        assertEquals(1, usecase.execute())
        assertEquals(0, usecase.execute())
        verify(exactly = 1) { audit.execute(revoked("Encerrou as próprias sessões nos outros aparelhos (1)")) }
    }

    @Test fun `RevokeSessionUseCase ADMIN encerra sessao de qualquer conta e gestor nao encerra a de ADMIN`() {
        val admin = user(Role.ADMIN, "Admin Fictício"); val manager = user(Role.MANAGER); val collaborator = user(Role.COLLABORATOR, "Colaboradora Fictícia")
        val adminSession = session(admin); val collaboratorSession = session(collaborator)
        every { closer.close(any(), any(), any()) } just Runs
        val usecase = RevokeSessionUseCase(sessions, users, closer, current, audit)

        signedIn(manager)
        assertFailsWith<AccessDeniedException> { usecase.execute(adminSession.id) }
        usecase.execute(collaboratorSession.id)
        verify(exactly = 1) { closer.close(collaboratorSession, manager.id, SessionRevokeReason.REVOKED_BY_ADMIN) }
        verify(exactly = 1) { audit.execute(revoked("Encerrou sessão de Colaboradora Fictícia: Chrome · tablet Android")) }

        signedIn(user(Role.ADMIN))
        usecase.execute(adminSession.id)
        verify(exactly = 1) { closer.close(adminSession, any(), SessionRevokeReason.REVOKED_BY_ADMIN) }
        verify(exactly = 1) { audit.execute(revoked("Encerrou sessão de Admin Fictício: Chrome · tablet Android")) }

        // Já encerrada: nada a fazer, nada a auditar. Inexistente: NOT_FOUND.
        adminSession.revoke(now, null, SessionRevokeReason.SIGN_OUT)
        usecase.execute(adminSession.id)
        every { sessions.findById(any()) } returns null
        assertFailsWith<NotFoundException> { usecase.execute(UUID.randomUUID()) }
        verify(exactly = 2) { closer.close(any(), any(), any()) }
        verify(exactly = 2) { audit.execute(any()) }
    }

    @Test fun `RevokeUserSessionsUseCase tira a conta de todos os aparelhos com a regra de gestao`() {
        val admin = user(Role.ADMIN, "Admin Fictício"); val manager = user(Role.MANAGER)
        val usecase = RevokeUserSessionsUseCase(users, closer, current, audit)
        signedIn(manager)
        assertFailsWith<AccessDeniedException> { usecase.execute(admin.id) }
        verify(exactly = 0) { closer.closeAllOfUser(any(), any(), any(), any()) }

        val other = user(Role.ADMIN)
        signedIn(other)
        every { closer.closeAllOfUser(admin.id, other.id, SessionRevokeReason.REVOKED_BY_ADMIN) } returns listOf(session(admin), session(admin))
        assertEquals(2, usecase.execute(admin.id))
        verify(exactly = 1) { audit.execute(revoked("Encerrou todas as sessões de Admin Fictício (2)")) }

        // A própria conta: cai inclusive o aparelho que pediu.
        every { closer.closeAllOfUser(other.id, other.id, SessionRevokeReason.REVOKED_BY_USER) } returns emptyList()
        assertEquals(0, usecase.execute(other.id))
        every { users.findById(any()) } returns null
        assertFailsWith<NotFoundException> { usecase.execute(UUID.randomUUID()) }
    }

    @Test fun `ListSessionsQuery mostra conta e aparelho marca a sessao atual e esconde ADMIN do gestor`() {
        val admin = user(Role.ADMIN); val manager = user(Role.MANAGER); val collaborator = user(Role.COLLABORATOR)
        val adminSession = session(admin); val managerSession = session(manager); val collaboratorSession = session(collaborator)
        every { sessions.findActive(now) } returns listOf(adminSession, managerSession, collaboratorSession)
        every { sessions.findActiveOfUser(collaborator.id, now) } returns listOf(collaboratorSession)
        val query = ListSessionsQuery(sessions, users, current, clock)

        signedIn(admin, adminSession)
        val all = query.execute()
        assertEquals(listOf(adminSession, managerSession, collaboratorSession), all.map { it.session })
        assertEquals(listOf(admin, manager, collaborator), all.map { it.user })
        assertEquals(listOf(true, false, false), all.map { it.current })
        assertEquals(listOf(collaboratorSession), query.execute(collaborator.id).map { it.session })

        signedIn(manager, managerSession)
        assertEquals(listOf(managerSession, collaboratorSession), query.execute().map { it.session })
    }

    @Test fun `ListMySessionsQuery devolve so as sessoes da pessoa com a atual marcada`() {
        val person = user(Role.COLLABORATOR); val here = session(person); val other = session(person)
        signedIn(person, here)
        every { sessions.findActiveOfUser(person.id, now) } returns listOf(other, here)
        val mine = ListMySessionsQuery(sessions, users, current, clock).execute()
        assertEquals(listOf(other, here), mine.map { it.session })
        assertEquals(listOf(false, true), mine.map { it.current })
        assertTrue(mine.all { it.user === person })
        verify(exactly = 0) { sessions.findActive(any()) }
    }

    private val detector = RefreshReuseDetector(sessions, users, closer, RefreshReusePolicy(java.time.Duration.ofSeconds(30)), audit, clock)
    private val stranger = ClientDevice(null, "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/141.0.0.0 Safari/537.36", "198.51.100.44")
    private fun rotated(owner: User, session: UserSession?, secondsAgo: Long) =
        RefreshToken(UUID.randomUUID(), owner.id, now.plusSeconds(600), createdAt = now.minusSeconds(900), sessionId = session?.id).apply { rotate(now.minusSeconds(secondsAgo)) }

    @Test fun `RefreshReuseDetector encerra a sessao e audita em nome da conta quando um refresh trocado reaparece`() {
        val person = user(Role.ADMIN, "Pessoa Afetada"); val here = session(person)
        every { closer.close(here, null, SessionRevokeReason.TOKEN_REUSE) } just Runs
        detector.inspect(rotated(person, here, secondsAgo = 31), stranger)
        verify(exactly = 1) { closer.close(here, null, SessionRevokeReason.TOKEN_REUSE) }
        val entry = slot<RegisterAuditEntryInput>()
        verify(exactly = 1) { audit.execute(capture(entry)) }
        assertEquals(AuditAction.SESSION_REVOKE, entry.captured.action); assertEquals("Session", entry.captured.resource)
        // Ninguém está autenticado numa renovação: a entrada fica na conta afetada, e diz de onde veio o pedido.
        assertEquals(AuditSubject(person.id, person.email, person.name), entry.captured.onBehalfOf)
        assertEquals(
            "Sessão de Pessoa Afetada em Chrome · tablet Android encerrada pelo sistema: um token de renovação já trocado foi reapresentado " +
                "(pedido veio de Chrome · Windows, IP 198.51.100.44). Pode ser cópia da sessão.",
            entry.captured.details,
        )
    }

    @Test fun `RefreshReuseDetector nao encerra na tolerancia nem sem troca nem sem sessao ativa`() {
        val person = user(Role.COLLABORATOR); val here = session(person)
        // Repetição inocente: chegou dentro da tolerância.
        detector.inspect(rotated(person, here, secondsAgo = 30), stranger)
        detector.inspect(rotated(person, here, secondsAgo = 0), stranger)
        // Nunca trocado: vencido, ou invalidado junto com a sessão.
        detector.inspect(RefreshToken(UUID.randomUUID(), person.id, now.minusSeconds(1), createdAt = now.minusSeconds(900), sessionId = here.id), stranger)
        detector.inspect(RefreshToken(UUID.randomUUID(), person.id, now.plusSeconds(600), revoked = true, createdAt = now.minusSeconds(900), sessionId = here.id), stranger)
        // Trocado há muito, mas não há sessão a proteger: sem sessão, sessão ausente, encerrada ou vencida.
        detector.inspect(rotated(person, null, secondsAgo = 3600), stranger)
        val gone = UUID.randomUUID(); every { sessions.findById(gone) } returns null
        detector.inspect(RefreshToken(UUID.randomUUID(), person.id, now.plusSeconds(600), createdAt = now, sessionId = gone).apply { rotate(now.minusSeconds(3600)) }, stranger)
        val closed = session(person).apply { revoke(now.minusSeconds(60), person.id, SessionRevokeReason.SIGN_OUT) }
        detector.inspect(rotated(person, closed, secondsAgo = 3600), stranger)
        val expired = UserSession.open(UUID.randomUUID(), person.id, tablet, now.minusSeconds(9000), now.minusSeconds(1), now.plusSeconds(6000)).also { every { sessions.findById(it.id) } returns it }
        detector.inspect(rotated(person, expired, secondsAgo = 3600), stranger)
        verify(exactly = 0) { closer.close(any(), any(), any()); audit.execute(any()) }
    }
}
