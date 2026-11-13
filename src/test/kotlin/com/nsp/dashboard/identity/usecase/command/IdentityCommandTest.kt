package com.nsp.dashboard.identity.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.identity.domain.*
import com.nsp.dashboard.identity.usecase.authorization.*
import com.nsp.dashboard.identity.usecase.port.*
import com.nsp.dashboard.shared.domain.*
import io.mockk.*
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.*

class IdentityCommandTest {
    private val audit = mockk<RegisterAuditEntryUseCase>(relaxed = true)
    private val now = Instant.parse("2026-01-01T00:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private val users = mockk<UserRepositoryPort>()
    private val passwords = mockk<PasswordHasherPort>()
    private val refresh = mockk<RefreshTokenRepositoryPort>()
    private val sessions = mockk<UserSessionRepositoryPort>()
    private val closer = mockk<SessionCloser>()
    private val device = ClientDevice("aparelho-ficticio-1", "Mozilla/5.0 (Windows NT 10.0) Chrome/141.0 Safari/537.36", "203.0.113.7")
    private val lifetime = SessionLifetime(java.time.Duration.ofDays(30))
    private fun session(owner: User, id: UUID = UUID.randomUUID()) =
        UserSession.open(id, owner.id, device, now, now.plusSeconds(600), now.plusSeconds(6000))
    private val tokens = mockk<TokenProviderPort>()
    private val current = mockk<CurrentUserProvider>()
    private val issuer = mockk<SessionTokenIssuer>()
    private val reuse = mockk<RefreshReuseDetector>(relaxed = true)
    private val permissions = mockk<PermissionRepositoryPort>()
    private val pair = TokenPair("access-test", "refresh-test")
    private fun user(role: Role = Role.MANAGER) = User.create("Nome", "user@exemplo.test", "hash", role, null, now)
    private fun actor(user: User, permissions: Set<String> = setOf("USER_UPDATE"), sessionId: UUID? = null) =
        AuthenticatedUser(user.id, user.email, user.name, user.role, permissions, sessionId = sessionId)

    @Test fun `AuthenticateUserUseCase normaliza email confere hash e emite sessao`() {
        val user = user()
        every { users.findByEmail(user.email) } returns user
        every { passwords.matches("senha", "hash") } returns true
        every { issuer.open(user, device) } returns pair
        every { users.save(user) } returns user
        val result = AuthenticateUserUseCase(users, passwords, issuer, clock).execute(AuthenticateUserInput("USER@EXEMPLO.TEST", "senha", device))
        assertSame(user, result.user)
        // Último acesso (reunião de 26/10): gravado no login, sem mexer na última edição do cadastro.
        assertEquals(clock.instant(), user.lastAccessAt); assertEquals(now, user.updatedAt)
        assertEquals(pair, result.tokens)
        verify(exactly = 1) { issuer.open(user, device) }
    }

    @Test fun `AuthenticateUserUseCase recusa senha errada inativo e ausente sem emitir`() {
        val user = user()
        every { users.findByEmail(any()) } returns user
        every { passwords.matches(any(), any()) } returns false
        val usecase = AuthenticateUserUseCase(users, passwords, issuer)
        assertEquals("INVALID_CREDENTIALS", assertFailsWith<AuthenticationFailedException> { usecase.execute(AuthenticateUserInput(user.email, "errada")) }.code)
        user.active = false
        every { passwords.matches(any(), any()) } returns true
        assertFailsWith<AuthenticationFailedException> { usecase.execute(AuthenticateUserInput(user.email, "correta")) }
        every { users.findByEmail(any()) } returns null
        every { passwords.hash(any()) } returns "dummy-hash"
        assertFailsWith<AuthenticationFailedException> { usecase.execute(AuthenticateUserInput(user.email, "correta")) }
        verify { passwords.matches("correta", "dummy-hash") }
        verify(exactly = 0) { issuer.open(any(), any()) }
    }

    @Test fun `CreateUserUseCase normaliza hash audita e persiste`() {
        val author = user(Role.ADMIN)
        every { users.existsByEmail("novo@exemplo.test") } returns false
        every { passwords.hash("senha-teste") } returns "encoded"
        every { current.find() } returns actor(author)
        every { users.save(any()) } answers { firstArg() }
        val result = CreateUserUseCase(users, passwords, current, clock, audit).execute(CreateUserInput(" Novo ", "NOVO@EXEMPLO.TEST", "senha-teste", Role.MANAGER))
        assertEquals("Novo", result.name)
        assertEquals("novo@exemplo.test", result.email)
        assertEquals("encoded", result.passwordHash)
        assertEquals(author.id, result.createdBy)
        assertEquals(now, result.createdAt)
        verify(exactly = 1) { audit.execute(RegisterAuditEntryInput(AuditAction.INSERT, "User", "Criou usuário: Novo ([email])")) }
    }

    @Test fun `CreateUserUseCase duplicado nao calcula hash nem salva`() {
        every { users.existsByEmail("user@exemplo.test") } returns true
        val ex = assertFailsWith<ConflictException> { CreateUserUseCase(users, passwords, current, clock, audit).execute(CreateUserInput("Nome", "USER@EXEMPLO.TEST", "senha-teste", Role.MANAGER)) }
        assertEquals("USER_ALREADY_EXISTS", ex.code)
        verify(exactly = 0) { passwords.hash(any()); users.save(any()); audit.execute(any()) }
    }

    @Test fun `UpdateUserUseCase ADMIN altera campos e revoga sessoes ao desativar`() {
        val target = user()
        every { current.require() } returns actor(user(Role.ADMIN))
        every { users.findById(target.id) } returns target
        every { users.save(target) } returns target
        every { closer.closeAllOfUser(target.id, any(), SessionRevokeReason.ACCOUNT_DEACTIVATED) } returns emptyList()
        val result = UpdateUserUseCase(users, closer, current, clock, audit).execute(UpdateUserInput(target.id, " Novo ", Role.ADMIN, false))
        assertEquals("Novo", result.name)
        assertEquals(Role.ADMIN, result.role)
        assertFalse(result.active)
        verify(exactly = 1) { closer.closeAllOfUser(target.id, any(), SessionRevokeReason.ACCOUNT_DEACTIVATED) }
    }

    @Test fun `UpdateUserUseCase MANAGER renomeia MANAGER mas nao promove nem desativa nem edita ADMIN`() {
        val target = user()
        every { current.require() } returns actor(target)
        every { users.findById(target.id) } returns target
        every { users.save(target) } returns target
        val usecase = UpdateUserUseCase(users, closer, current, clock, audit)
        assertEquals("Outro", usecase.execute(UpdateUserInput(target.id, name = "Outro")).name)
        assertFailsWith<AccessDeniedException> { usecase.execute(UpdateUserInput(target.id, role = Role.ADMIN)) }
        assertFailsWith<AccessDeniedException> { usecase.execute(UpdateUserInput(target.id, active = false)) }
        target.role = Role.ADMIN
        assertFailsWith<AccessDeniedException> { usecase.execute(UpdateUserInput(target.id, name = "Negado")) }
        verify(exactly = 1) { users.save(any()) }
    }

    @Test fun `UpdateUserUseCase usuario inexistente devolve NOT_FOUND`() {
        every { current.require() } returns actor(user(Role.ADMIN))
        every { users.findById(any()) } returns null
        assertFailsWith<NotFoundException> { UpdateUserUseCase(users, closer, current, clock, audit).execute(UpdateUserInput(UUID.randomUUID())) }
    }

    @Test fun `DeactivateUserUseCase soft delete salva e revoga sessoes`() {
        val target = user()
        every { users.findById(target.id) } returns target
        every { users.save(target) } returns target
        val admin = user(Role.ADMIN)
        every { current.find() } returns actor(admin)
        every { closer.closeAllOfUser(target.id, admin.id, SessionRevokeReason.ACCOUNT_DEACTIVATED) } returns emptyList()
        DeactivateUserUseCase(users, closer, current, clock, audit).execute(target.id)
        assertFalse(target.active)
        assertEquals(now, target.updatedAt)
        verify { users.save(target); closer.closeAllOfUser(target.id, admin.id, SessionRevokeReason.ACCOUNT_DEACTIVATED) }
        verify(exactly = 1) { audit.execute(RegisterAuditEntryInput(AuditAction.DELETE, "User", "Removeu usuário: Nome ([email])")) }
    }

    @Test fun `DeactivateUserUseCase ausente nao salva nem revoga`() {
        every { users.findById(any()) } returns null
        assertFailsWith<NotFoundException> { DeactivateUserUseCase(users, closer, current, clock, audit).execute(UUID.randomUUID()) }
        verify(exactly = 0) { users.save(any()); closer.closeAllOfUser(any(), any(), any(), any()) }
    }

    @Test fun `ChangePasswordUseCase propria senha dispensa USER_UPDATE mantem este aparelho e derruba os outros`() {
        val target = user()
        val here = UUID.randomUUID()
        every { current.require() } returns actor(target, emptySet(), here)
        every { users.findById(target.id) } returns target
        every { passwords.hash("nova-senha") } returns "new-hash"
        every { users.save(target) } returns target
        every { closer.closeAllOfUser(target.id, target.id, SessionRevokeReason.PASSWORD_CHANGE, here) } returns emptyList()
        ChangePasswordUseCase(users, passwords, closer, current, clock, audit).execute(ChangePasswordInput(target.id, "nova-senha"))
        assertEquals("new-hash", target.passwordHash)
        verify(exactly = 1) { closer.closeAllOfUser(target.id, target.id, SessionRevokeReason.PASSWORD_CHANGE, here) }
        verify(exactly = 1) { audit.execute(RegisterAuditEntryInput(AuditAction.PASSWORD_CHANGE, "User", "Alterou senha: Nome ([email])")) }
    }

    @Test fun `ChangePasswordUseCase sem USER_UPDATE recusa antes de buscar outro usuario`() {
        every { current.require() } returns actor(user(), emptySet())
        val ex = assertFailsWith<AccessDeniedException> { ChangePasswordUseCase(users, passwords, closer, current, clock, audit).execute(ChangePasswordInput(UUID.randomUUID(), "nova-senha")) }
        assertEquals("USER_UPDATE", ex.requiredPermission)
        verify(exactly = 0) { users.findById(any()); passwords.hash(any()) }
    }

    @Test fun `ChangePasswordUseCase MANAGER nao assume ADMIN`() {
        val target = user(Role.ADMIN)
        every { current.require() } returns actor(user())
        every { users.findById(target.id) } returns target
        assertFailsWith<AccessDeniedException> { ChangePasswordUseCase(users, passwords, closer, current, clock, audit).execute(ChangePasswordInput(target.id, "nova-senha")) }
        verify(exactly = 0) { passwords.hash(any()); users.save(any()) }
    }

    @Test fun `ChangePasswordUseCase ADMIN altera senha alheia derruba todos os aparelhos e ausente retorna NOT_FOUND`() {
        val target = user()
        val admin = user(Role.ADMIN)
        every { current.require() } returns actor(admin, sessionId = UUID.randomUUID())
        every { users.findById(target.id) } returns target
        every { passwords.hash(any()) } returns "new-hash"
        every { users.save(target) } returns target
        every { closer.closeAllOfUser(target.id, admin.id, SessionRevokeReason.PASSWORD_CHANGE, null) } returns emptyList()
        val usecase = ChangePasswordUseCase(users, passwords, closer, current, clock, audit)
        usecase.execute(ChangePasswordInput(target.id, "nova-senha"))
        assertEquals("new-hash", target.passwordHash)
        // A sessão de quem definiu a senha não é do alvo: nenhuma sessão dele é poupada.
        verify(exactly = 1) { closer.closeAllOfUser(target.id, admin.id, SessionRevokeReason.PASSWORD_CHANGE, null) }
        every { users.findById(any()) } returns null
        assertFailsWith<NotFoundException> { usecase.execute(ChangePasswordInput(UUID.randomUUID(), "nova-senha")) }
    }

    @Test fun `SessionTokenIssuer abre sessao do aparelho com teto e liga os dois tokens a ela`() {
        val target = user()
        val ceiling = now.plus(lifetime.max)
        val sid = slot<UUID>()
        val access = IssuedToken("access-test", UUID.randomUUID(), now.plusSeconds(30))
        val renewal = IssuedToken("refresh-test", UUID.randomUUID(), now.plusSeconds(90))
        every { tokens.issue(target.email, TokenType.ACCESS, capture(sid), ceiling) } returns access
        every { tokens.issue(target.email, TokenType.REFRESH, any(), ceiling) } returns renewal
        val opened = slot<UserSession>()
        every { sessions.save(capture(opened)) } answers { firstArg() }
        val stored = slot<RefreshToken>()
        every { refresh.save(capture(stored)) } answers { firstArg() }
        assertEquals(pair, SessionTokenIssuer(tokens, refresh, sessions, lifetime, clock).open(target, device))
        assertEquals(sid.captured, opened.captured.id)
        assertEquals(target.id, opened.captured.userId)
        assertEquals(device.deviceId, opened.captured.deviceId); assertEquals(device.userAgent, opened.captured.userAgent); assertEquals(device.ip, opened.captured.ip)
        assertEquals(now, opened.captured.createdAt); assertEquals(now, opened.captured.lastSeenAt)
        // Parada até a validade do refresh; teto de 30 dias a contar do login.
        assertEquals(renewal.expiresAt, opened.captured.idleExpiresAt)
        assertEquals(ceiling, opened.captured.absoluteExpiresAt)
        assertEquals(renewal.jti, stored.captured.jti)
        assertEquals(target.id, stored.captured.userId)
        assertEquals(sid.captured, stored.captured.sessionId)
        assertEquals(renewal.expiresAt, stored.captured.expiresAt)
        assertEquals(now, stored.captured.createdAt)
        assertFalse(stored.captured.revoked)
        // A sessão é gravada antes do refresh que aponta para ela; só o refresh é guardado.
        verifyOrder { sessions.save(any()); refresh.save(any()) }
        verify(exactly = 1) { refresh.save(any()) }
    }

    @Test fun `SessionTokenIssuer renova na mesma sessao sem passar do teto e atualiza o aparelho`() {
        val target = user()
        val open = UserSession.open(UUID.randomUUID(), target.id, ClientDevice.UNKNOWN, now.minusSeconds(100), now.plusSeconds(10), now.plusSeconds(50))
        val renewal = IssuedToken("refresh-test", UUID.randomUUID(), now.plusSeconds(50))
        every { tokens.issue(target.email, TokenType.ACCESS, open.id, open.absoluteExpiresAt) } returns IssuedToken("access-test", UUID.randomUUID(), now.plusSeconds(30))
        every { tokens.issue(target.email, TokenType.REFRESH, open.id, open.absoluteExpiresAt) } returns renewal
        every { sessions.save(open) } returns open
        val stored = slot<RefreshToken>()
        every { refresh.save(capture(stored)) } answers { firstArg() }
        assertEquals(pair, SessionTokenIssuer(tokens, refresh, sessions, lifetime, clock).renew(target, open, device))
        assertEquals(now, open.lastSeenAt); assertEquals(renewal.expiresAt, open.idleExpiresAt)
        assertEquals(now.minusSeconds(100), open.createdAt); assertEquals(now.plusSeconds(50), open.absoluteExpiresAt)
        assertEquals(device.userAgent, open.userAgent); assertEquals(device.ip, open.ip); assertEquals(device.deviceId, open.deviceId)
        assertEquals(open.id, stored.captured.sessionId)
    }

    @Test fun `SessionCloser encerra a sessao e os refresh dela e poupa a sessao excluida`() {
        val owner = user(); val admin = user(Role.ADMIN)
        val one = session(owner); val here = session(owner)
        every { sessions.save(any()) } answers { firstArg() }
        every { refresh.revokeAllOfSession(any()) } just Runs
        every { refresh.revokeAllOfUser(any(), any()) } just Runs
        every { sessions.findActiveOfUser(owner.id, now) } returns listOf(one, here)
        val usecase = SessionCloser(sessions, refresh, clock)
        usecase.close(one, admin.id, SessionRevokeReason.REVOKED_BY_ADMIN)
        assertEquals(now, one.revokedAt); assertEquals(admin.id, one.revokedBy); assertEquals(SessionRevokeReason.REVOKED_BY_ADMIN, one.revokeReason)
        assertFalse(one.isActiveAt(now))
        verify(exactly = 1) { refresh.revokeAllOfSession(one.id) }
        // Encerrar de novo não troca o registro de quem encerrou.
        usecase.close(one, owner.id, SessionRevokeReason.SIGN_OUT)
        assertEquals(admin.id, one.revokedBy); assertEquals(SessionRevokeReason.REVOKED_BY_ADMIN, one.revokeReason)
        val another = session(owner)
        every { sessions.findActiveOfUser(owner.id, now) } returns listOf(another, here)
        assertEquals(listOf(another), usecase.closeAllOfUser(owner.id, owner.id, SessionRevokeReason.PASSWORD_CHANGE, exceptSessionId = here.id))
        assertNotNull(another.revokedAt); assertNull(here.revokedAt)
        verify(exactly = 1) { refresh.revokeAllOfUser(owner.id, here.id) }
        every { sessions.findActiveOfUser(owner.id, now) } returns listOf(here)
        assertEquals(listOf(here), usecase.closeAllOfUser(owner.id, admin.id, SessionRevokeReason.REVOKED_BY_ADMIN))
        assertEquals(SessionRevokeReason.REVOKED_BY_ADMIN, here.revokeReason)
        verify(exactly = 1) { refresh.revokeAllOfUser(owner.id, null) }
    }

    @Test fun `RefreshTokenUseCase rotaciona revoga antigo antes de emitir novo na mesma sessao`() {
        val target = user()
        val open = session(target)
        val stored = RefreshToken(UUID.randomUUID(), target.id, now.plusSeconds(60), createdAt = now, sessionId = open.id)
        every { tokens.parse("refresh-test", TokenType.REFRESH) } returns TokenClaims(target.email, TokenType.REFRESH, stored.jti, open.id)
        every { refresh.findByJti(stored.jti) } returns stored
        every { users.findById(target.id) } returns target
        every { sessions.findById(open.id) } returns open
        every { refresh.save(stored) } returns stored
        every { users.save(target) } returns target
        every { issuer.renew(target, open, device) } returns pair
        assertEquals(pair, RefreshTokenUseCase(tokens, refresh, users, sessions, issuer, reuse, clock).execute(RefreshSessionInput("refresh-test", device)))
        assertTrue(stored.revoked)
        assertEquals(now, stored.rotatedAt)
        verifyOrder { refresh.save(stored); issuer.renew(target, open, device) }
        verify(exactly = 0) { reuse.inspect(any(), any()) }
    }

    @Test fun `RefreshTokenUseCase recusa invalido ausente revogado expirado usuario inativo e sessao encerrada`() {
        val usecase = RefreshTokenUseCase(tokens, refresh, users, sessions, issuer, reuse, clock)
        fun attempt(value: String) = assertFailsWith<AuthenticationFailedException> { usecase.execute(RefreshSessionInput(value, device)) }
        every { tokens.parse(any(), TokenType.REFRESH) } returns null
        assertEquals("TOKEN_INVALID", attempt("invalid").code)
        val target = user()
        val open = session(target)
        val stored = RefreshToken(UUID.randomUUID(), target.id, now.plusSeconds(60), createdAt = now, sessionId = open.id)
        every { tokens.parse(any(), TokenType.REFRESH) } returns TokenClaims(target.email, TokenType.REFRESH, stored.jti, open.id)
        every { refresh.findByJti(stored.jti) } returns null
        attempt("missing")
        // Ausente não tem o que inspecionar; o que existe mas não vale mais passa pela detecção de reuso antes da recusa.
        verify(exactly = 0) { reuse.inspect(any(), any()) }
        every { refresh.findByJti(stored.jti) } returns stored
        stored.rotate(now)
        assertEquals("TOKEN_INVALID", attempt("revoked").code)
        verify(exactly = 1) { reuse.inspect(stored, device) }
        val expired = RefreshToken(stored.jti, target.id, now, createdAt = now, sessionId = open.id)
        every { refresh.findByJti(stored.jti) } returns expired
        attempt("expired")
        verify(exactly = 1) { reuse.inspect(expired, device) }
        stored.revoked = false
        every { refresh.findByJti(stored.jti) } returns stored
        every { users.findById(target.id) } returns null
        attempt("missing-user")
        target.active = false
        every { users.findById(target.id) } returns target
        attempt("inactive-user")
        target.active = true
        // Sessão: ausente, encerrada, vencida no teto, e refresh antigo sem sessão.
        every { sessions.findById(open.id) } returns null
        attempt("missing-session")
        open.revoke(now, null, SessionRevokeReason.REVOKED_BY_ADMIN)
        every { sessions.findById(open.id) } returns open
        assertEquals("TOKEN_INVALID", attempt("revoked-session").code)
        every { sessions.findById(open.id) } returns UserSession.open(open.id, target.id, device, now.minusSeconds(100), now.plusSeconds(600), now)
        attempt("session-past-ceiling")
        every { refresh.findByJti(stored.jti) } returns RefreshToken(stored.jti, target.id, now.plusSeconds(60), createdAt = now)
        attempt("token-without-session")
        verify(exactly = 0) { issuer.renew(any(), any(), any()); refresh.save(any()) }
        // Refresh em vigor recusado por outro motivo (usuário, sessão) não é reuso.
        verify(exactly = 2) { reuse.inspect(any(), any()) }
    }

    @Test fun `GrantRolePermissionUseCase confere existencia antes de conceder`() {
        val permission = Permission(UUID.randomUUID(), "USER_VIEW", "Permission", sortOrder = 0)
        every { permissions.findById(permission.id) } returns permission
        every { permissions.grant(Role.MANAGER, permission.id) } just Runs
        val usecase = GrantRolePermissionUseCase(permissions, audit)
        usecase.execute(Role.MANAGER, permission.id)
        verifyOrder { permissions.findById(permission.id); permissions.grant(Role.MANAGER, permission.id); audit.execute(RegisterAuditEntryInput(AuditAction.ADD_PERMISSION, "RolePermission", "Adicionou permissão USER_VIEW à função MANAGER")) }
        every { permissions.findById(any()) } returns null
        assertFailsWith<NotFoundException> { usecase.execute(Role.ADMIN, UUID.randomUUID()) }
        verify(exactly = 1) { permissions.grant(any(), any()) }
    }

    @Test fun `RevokeRolePermissionUseCase confere existencia antes de revogar`() {
        val permission = Permission(UUID.randomUUID(), "USER_VIEW", "Permission", sortOrder = 0)
        every { permissions.findById(permission.id) } returns permission
        every { permissions.revoke(Role.MANAGER, permission.id) } just Runs
        val usecase = RevokeRolePermissionUseCase(permissions, audit)
        usecase.execute(Role.MANAGER, permission.id)
        verifyOrder { permissions.findById(permission.id); permissions.revoke(Role.MANAGER, permission.id); audit.execute(RegisterAuditEntryInput(AuditAction.REMOVE_PERMISSION, "RolePermission", "Removeu permissão USER_VIEW da função MANAGER")) }
        every { permissions.findById(any()) } returns null
        assertFailsWith<NotFoundException> { usecase.execute(Role.ADMIN, UUID.randomUUID()) }
        verify(exactly = 1) { permissions.revoke(any(), any()) }
    }
}
