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
    private val tokens = mockk<TokenProviderPort>()
    private val current = mockk<CurrentUserProvider>()
    private val issuer = mockk<SessionTokenIssuer>()
    private val permissions = mockk<PermissionRepositoryPort>()
    private val pair = TokenPair("access-test", "refresh-test")
    private fun user(role: Role = Role.MANAGER) = User.create("Nome", "user@exemplo.test", "hash", role, null, now)
    private fun actor(user: User, permissions: Set<String> = setOf("USER_UPDATE")) =
        AuthenticatedUser(user.id, user.email, user.name, user.role, permissions)

    @Test fun `AuthenticateUserUseCase normaliza email confere hash e emite sessao`() {
        val user = user()
        every { users.findByEmail(user.email) } returns user
        every { passwords.matches("senha", "hash") } returns true
        every { issuer.issueFor(user) } returns pair
        every { users.save(user) } returns user
        val result = AuthenticateUserUseCase(users, passwords, issuer, clock).execute(AuthenticateUserInput("USER@EXEMPLO.TEST", "senha"))
        assertSame(user, result.user)
        // Último acesso (reunião de 26/10): gravado no login, sem mexer na última edição do cadastro.
        assertEquals(clock.instant(), user.lastAccessAt); assertEquals(now, user.updatedAt)
        assertEquals(pair, result.tokens)
        verify(exactly = 1) { issuer.issueFor(user) }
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
        verify(exactly = 0) { issuer.issueFor(any()) }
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
        every { refresh.revokeAllOfUser(target.id) } just Runs
        val result = UpdateUserUseCase(users, refresh, current, clock, audit).execute(UpdateUserInput(target.id, " Novo ", Role.ADMIN, false))
        assertEquals("Novo", result.name)
        assertEquals(Role.ADMIN, result.role)
        assertFalse(result.active)
        verify(exactly = 1) { refresh.revokeAllOfUser(target.id) }
    }

    @Test fun `UpdateUserUseCase MANAGER renomeia MANAGER mas nao promove nem desativa nem edita ADMIN`() {
        val target = user()
        every { current.require() } returns actor(target)
        every { users.findById(target.id) } returns target
        every { users.save(target) } returns target
        val usecase = UpdateUserUseCase(users, refresh, current, clock, audit)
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
        assertFailsWith<NotFoundException> { UpdateUserUseCase(users, refresh, current, clock, audit).execute(UpdateUserInput(UUID.randomUUID())) }
    }

    @Test fun `DeactivateUserUseCase soft delete salva e revoga sessoes`() {
        val target = user()
        every { users.findById(target.id) } returns target
        every { users.save(target) } returns target
        every { refresh.revokeAllOfUser(target.id) } just Runs
        DeactivateUserUseCase(users, refresh, clock, audit).execute(target.id)
        assertFalse(target.active)
        assertEquals(now, target.updatedAt)
        verify { users.save(target); refresh.revokeAllOfUser(target.id) }
        verify(exactly = 1) { audit.execute(RegisterAuditEntryInput(AuditAction.DELETE, "User", "Removeu usuário: Nome ([email])")) }
    }

    @Test fun `DeactivateUserUseCase ausente nao salva nem revoga`() {
        every { users.findById(any()) } returns null
        assertFailsWith<NotFoundException> { DeactivateUserUseCase(users, refresh, clock, audit).execute(UUID.randomUUID()) }
        verify(exactly = 0) { users.save(any()); refresh.revokeAllOfUser(any()) }
    }

    @Test fun `ChangePasswordUseCase propria senha dispensa USER_UPDATE e revoga sessoes`() {
        val target = user()
        every { current.require() } returns actor(target, emptySet())
        every { users.findById(target.id) } returns target
        every { passwords.hash("nova-senha") } returns "new-hash"
        every { users.save(target) } returns target
        every { refresh.revokeAllOfUser(target.id) } just Runs
        ChangePasswordUseCase(users, passwords, refresh, current, clock, audit).execute(ChangePasswordInput(target.id, "nova-senha"))
        assertEquals("new-hash", target.passwordHash)
        verify { refresh.revokeAllOfUser(target.id) }
        verify(exactly = 1) { audit.execute(RegisterAuditEntryInput(AuditAction.PASSWORD_CHANGE, "User", "Alterou senha: Nome ([email])")) }
    }

    @Test fun `ChangePasswordUseCase sem USER_UPDATE recusa antes de buscar outro usuario`() {
        every { current.require() } returns actor(user(), emptySet())
        val ex = assertFailsWith<AccessDeniedException> { ChangePasswordUseCase(users, passwords, refresh, current, clock, audit).execute(ChangePasswordInput(UUID.randomUUID(), "nova-senha")) }
        assertEquals("USER_UPDATE", ex.requiredPermission)
        verify(exactly = 0) { users.findById(any()); passwords.hash(any()) }
    }

    @Test fun `ChangePasswordUseCase MANAGER nao assume ADMIN`() {
        val target = user(Role.ADMIN)
        every { current.require() } returns actor(user())
        every { users.findById(target.id) } returns target
        assertFailsWith<AccessDeniedException> { ChangePasswordUseCase(users, passwords, refresh, current, clock, audit).execute(ChangePasswordInput(target.id, "nova-senha")) }
        verify(exactly = 0) { passwords.hash(any()); users.save(any()) }
    }

    @Test fun `ChangePasswordUseCase ADMIN altera senha alheia e ausente retorna NOT_FOUND`() {
        val target = user()
        every { current.require() } returns actor(user(Role.ADMIN))
        every { users.findById(target.id) } returns target
        every { passwords.hash(any()) } returns "new-hash"
        every { users.save(target) } returns target
        every { refresh.revokeAllOfUser(target.id) } just Runs
        val usecase = ChangePasswordUseCase(users, passwords, refresh, current, clock, audit)
        usecase.execute(ChangePasswordInput(target.id, "nova-senha"))
        assertEquals("new-hash", target.passwordHash)
        every { users.findById(any()) } returns null
        assertFailsWith<NotFoundException> { usecase.execute(ChangePasswordInput(UUID.randomUUID(), "nova-senha")) }
    }

    @Test fun `SessionTokenIssuer emite tipos corretos e guarda somente refresh`() {
        val target = user()
        val access = IssuedToken("access-test", UUID.randomUUID(), now.plusSeconds(30))
        val renewal = IssuedToken("refresh-test", UUID.randomUUID(), now.plusSeconds(90))
        every { tokens.issue(target.email, TokenType.ACCESS) } returns access
        every { tokens.issue(target.email, TokenType.REFRESH) } returns renewal
        val stored = slot<RefreshToken>()
        every { refresh.save(capture(stored)) } answers { firstArg() }
        assertEquals(pair, SessionTokenIssuer(tokens, refresh, clock).issueFor(target))
        assertEquals(renewal.jti, stored.captured.jti)
        assertEquals(target.id, stored.captured.userId)
        assertEquals(renewal.expiresAt, stored.captured.expiresAt)
        assertEquals(now, stored.captured.createdAt)
        assertFalse(stored.captured.revoked)
        verify(exactly = 1) { refresh.save(any()) }
    }

    @Test fun `RefreshTokenUseCase rotaciona revoga antigo antes de emitir novo`() {
        val target = user()
        val stored = RefreshToken(UUID.randomUUID(), target.id, now.plusSeconds(60), createdAt = now)
        every { tokens.parse("refresh-test", TokenType.REFRESH) } returns TokenClaims(target.email, TokenType.REFRESH, stored.jti)
        every { refresh.findByJti(stored.jti) } returns stored
        every { users.findById(target.id) } returns target
        every { refresh.save(stored) } returns stored
        every { users.save(target) } returns target
        every { issuer.issueFor(target) } returns pair
        assertEquals(pair, RefreshTokenUseCase(tokens, refresh, users, issuer, clock).execute("refresh-test"))
        assertTrue(stored.revoked)
        verifyOrder { refresh.save(stored); issuer.issueFor(target) }
    }

    @Test fun `RefreshTokenUseCase recusa invalido ausente revogado expirado e usuario inativo`() {
        val usecase = RefreshTokenUseCase(tokens, refresh, users, issuer, clock)
        every { tokens.parse(any(), TokenType.REFRESH) } returns null
        assertEquals("TOKEN_INVALID", assertFailsWith<AuthenticationFailedException> { usecase.execute("invalid") }.code)
        val target = user()
        val stored = RefreshToken(UUID.randomUUID(), target.id, now.plusSeconds(60), createdAt = now)
        every { tokens.parse(any(), TokenType.REFRESH) } returns TokenClaims(target.email, TokenType.REFRESH, stored.jti)
        every { refresh.findByJti(stored.jti) } returns null
        assertFailsWith<AuthenticationFailedException> { usecase.execute("missing") }
        every { refresh.findByJti(stored.jti) } returns stored
        stored.revoke()
        assertFailsWith<AuthenticationFailedException> { usecase.execute("revoked") }
        every { refresh.findByJti(stored.jti) } returns RefreshToken(stored.jti, target.id, now, createdAt = now)
        assertFailsWith<AuthenticationFailedException> { usecase.execute("expired") }
        stored.revoked = false
        every { refresh.findByJti(stored.jti) } returns stored
        every { users.findById(target.id) } returns null
        assertFailsWith<AuthenticationFailedException> { usecase.execute("missing-user") }
        target.active = false
        every { users.findById(target.id) } returns target
        assertFailsWith<AuthenticationFailedException> { usecase.execute("inactive-user") }
        verify(exactly = 0) { issuer.issueFor(any()); refresh.save(any()) }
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
