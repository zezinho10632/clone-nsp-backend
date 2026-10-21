package com.nsp.dashboard.identity.usecase

import com.nsp.dashboard.identity.domain.*
import com.nsp.dashboard.identity.usecase.authorization.*
import com.nsp.dashboard.identity.usecase.port.*
import com.nsp.dashboard.identity.usecase.query.*
import com.nsp.dashboard.identity.usecase.command.*
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.audit.usecase.port.AuditLogRepositoryPort
import com.nsp.dashboard.audit.domain.AuditLog
import com.nsp.dashboard.shared.domain.AccessDeniedException
import com.nsp.dashboard.shared.domain.ValidationException
import io.mockk.*
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.*

class FakeScreenAccess : ScreenAccessRepositoryPort {
    val roles = mutableMapOf<Role, MutableMap<String, Boolean>>()
    val users = mutableMapOf<UUID, MutableMap<String, Boolean>>()
    override fun roleAccess(role: Role) = roles[role].orEmpty().toMap()
    override fun userAccess(userId: UUID) = users[userId].orEmpty().toMap()
    override fun saveRole(role: Role, screen: String, allowed: Boolean) { roles.getOrPut(role) { mutableMapOf() }[screen] = allowed }
    override fun saveUser(userId: UUID, screen: String, allowed: Boolean?) {
        val row = users.getOrPut(userId) { mutableMapOf() }
        if (allowed == null) row.remove(screen) else row[screen] = allowed
    }
}

class ScreenAccessUseCasesTest {
    private val id = UUID.randomUUID()
    private var actor = AuthenticatedUser(id, "admin@exemplo.test", "Admin Fictício", Role.ADMIN, emptySet())
    private val current = object : CurrentUserProvider {
        override fun require() = actor
        override fun find() = actor
    }
    private val access = FakeScreenAccess()
    private val users = mockk<UserRepositoryPort>()
    private val entries = mutableListOf<AuditLog>()
    private val auditPort = mockk<AuditLogRepositoryPort> {
        every { append(any()) } answers { firstArg<AuditLog>().also(entries::add) }
    }
    private val audit = RegisterAuditEntryUseCase(auditPort, current, Clock.fixed(Instant.parse("2030-01-01T00:00:00Z"), ZoneOffset.UTC))
    private val authorization = ScreenAccessAuthorization(current)
    private val catalog = ScreenCatalog.screens.flatMap { it.permissions }.distinct().mapIndexed { i, name -> Permission(UUID.nameUUIDFromBytes(name.toByteArray()), name, name, true, i) }
    private val permissions = mockk<PermissionRepositoryPort>(relaxUnitFun = true) {
        every { findAll(any()) } returns org.springframework.data.domain.PageImpl(catalog)
    }
    private val roleChange = SetRoleScreenAccessUseCase(access, authorization, audit, permissions)
    private fun id(name: String) = UUID.nameUUIDFromBytes(name.toByteArray())
    private val userChange = SetUserScreenAccessUseCase(access, authorization, audit, users)
    private fun user(role: Role = Role.MANAGER): User = User.create("Pessoa Fictícia", "pessoa@exemplo.test", "hash-ficticio", role, null, Instant.now())

    @Test fun `audita autor alvo tela e valor anterior e novo inclusive retorno a heranca`() {
        val person = user(); every { users.findById(person.id) } returns person
        roleChange.execute(Role.MANAGER, "dashboard", true)
        userChange.execute(person.id, "dashboard", false)
        val query = GetUserScreenAccessQuery(access, users, authorization)
        assertEquals(UserScreenAccess("dashboard", true, false, false), query.execute(person.id).first { it.screen == "dashboard" })
        userChange.execute(person.id, "dashboard", null)
        assertEquals(UserScreenAccess("dashboard", true, null, true), query.execute(person.id).first { it.screen == "dashboard" })
        assertEquals(3, entries.size)
        assertTrue(entries.all { it.userId == id })
        assertTrue(entries.last().details.contains("false -> null"))
        assertTrue(entries.last().details.contains(person.id.toString()))
        assertTrue(entries.last().details.contains("screen=dashboard"))
    }
    @Test fun `gestor e colaborador nao leem nem alteram acessos de terceiros`() {
        for (role in listOf(Role.MANAGER, Role.COLLABORATOR)) {
            actor = actor.copy(role = role)
            assertFailsWith<AccessDeniedException> { roleChange.execute(Role.MANAGER, "dashboard", true) }
            assertFailsWith<AccessDeniedException> { userChange.execute(UUID.randomUUID(), "dashboard", true) }
            assertFailsWith<AccessDeniedException> { GetUserScreenAccessQuery(access, users, authorization).execute(UUID.randomUUID()) }
            assertFailsWith<AccessDeniedException> { GetRoleScreenAccessQuery(access, authorization).execute() }
            assertFailsWith<AccessDeniedException> { ListAccessScreensQuery(authorization).execute() }
        }
        assertTrue(entries.isEmpty())
    }
    @Test fun `admin e telas administrativas nao sao editaveis e chave desconhecida falha`() {
        assertFailsWith<ValidationException> { roleChange.execute(Role.ADMIN, "dashboard", false) }
        assertFailsWith<ValidationException> { roleChange.execute(Role.MANAGER, "usuarios", true) }
        assertFailsWith<ValidationException> { roleChange.execute(Role.COLLABORATOR, "acessos", true) }
        assertFailsWith<ValidationException> { roleChange.execute(Role.MANAGER, "desconhecida", true) }
        val admin = user(Role.ADMIN); every { users.findById(admin.id) } returns admin
        assertFailsWith<ValidationException> { userChange.execute(admin.id, "dashboard", false) }
        assertTrue(entries.isEmpty())
    }
    @Test fun `campos e distribuicao sozinhos nao liberam fichas de pacientes`() {
        val policy = com.nsp.dashboard.monitoring.usecase.authorization.MonitoringAccessPolicy(current, mockk(), mockk())
        for (permission in setOf("MONITORING_FIELDS_MANAGE", "MONITORING_DISTRIBUTION_MANAGE")) {
            actor = actor.copy(role = Role.MANAGER, permissions = setOf(permission))
            policy.requireRead()
            assertFailsWith<AccessDeniedException> { policy.requireEntryRead() }
        }
        actor = actor.copy(permissions = setOf("MONITORING_ENTRY_CREATE"))
        policy.requireEntryRead()
    }

    @Test fun `resolucao relê o repositorio em cada requisicao`() {
        val permissions = mockk<PermissionRepositoryPort> { every { findNamesByRole(Role.MANAGER) } returns setOf("CUSTOM") }
        val query = ResolveScreenAccessQuery(access, permissions)
        assertEquals(setOf("CUSTOM"), query.execute(id, Role.MANAGER).permissions)
        access.saveUser(id, "raio-x", true)
        assertTrue("XRAY_MANAGE" in query.execute(id, Role.MANAGER).permissions)
        access.saveUser(id, "raio-x", false)
        assertFalse("XRAY_MANAGE" in query.execute(id, Role.MANAGER).permissions)
    }
    @Test fun `ligar e desligar tela no cargo sincroniza as permissoes do cargo`() {
        roleChange.execute(Role.MANAGER, "serie-historica", true)
        roleChange.execute(Role.MANAGER, "raio-x", true)
        verify { permissions.grant(Role.MANAGER, id("XRAY_MANAGE")) }
        roleChange.execute(Role.MANAGER, "raio-x", false)
        verify { permissions.revoke(Role.MANAGER, id("XRAY_MANAGE")) }
        // PERIOD_VIEW e SECTOR_VIEW continuam: a Série Histórica do cargo ainda usa.
        verify(exactly = 0) { permissions.revoke(Role.MANAGER, id("SECTOR_VIEW")) }
        verify(exactly = 0) { permissions.revoke(Role.MANAGER, id("PERIOD_VIEW")) }
    }
}
