package com.nsp.dashboard.identity.adapter.rest

import com.nsp.dashboard.TestcontainersConfiguration
import com.nsp.dashboard.identity.adapter.persistence.RefreshTokenJpaRepository
import com.nsp.dashboard.identity.adapter.persistence.UserJpaRepository
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.domain.User
import com.nsp.dashboard.identity.usecase.port.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.springframework.boot.test.system.CapturedOutput
import org.springframework.boot.test.system.OutputCaptureExtension
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request
import tools.jackson.databind.ObjectMapper
import java.time.Instant
import java.util.UUID
import kotlin.test.*

@ExtendWith(OutputCaptureExtension::class)
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class IdentityAcceptanceTest {
    @Autowired lateinit var mvc: MockMvc
    @Autowired lateinit var mapper: ObjectMapper
    @Autowired lateinit var users: UserRepositoryPort
    @Autowired lateinit var permissions: PermissionRepositoryPort
    @Autowired lateinit var passwords: PasswordHasherPort
    @Autowired lateinit var userRepository: UserJpaRepository
    @Autowired lateinit var refreshRepository: RefreshTokenJpaRepository
    private val password = "senha-ficticia-123"
    // lastAccessAt: pedido da reunião de 26/10/2026 (saber se a pessoa entrou no sistema); não existe no original.
    private val userFields = listOf("id", "name", "email", "role", "active", "createdAt", "updatedAt", "createdBy", "profileImageUrl", "lastAccessAt")
    private val permissionFields = listOf("id", "name", "description", "active")
    private val adminOnly = setOf("USER_CREATE", "USER_DELETE", "SECTOR_DELETE", "AUDIT_LOG_VIEW", "PERMISSION_VIEW", "ROLE_VIEW", "ROLE_PERMISSION_VIEW", "ROLE_PERMISSION_UPDATE", "ROLE_PERMISSION_DELETE")

    @Autowired lateinit var jdbc: org.springframework.jdbc.core.JdbcTemplate

    @BeforeEach fun cleanUsers() {
        // O contexto Spring é compartilhado; remove também referências de monitoramento de outros testes.
        jdbc.update("DELETE FROM periods")
        refreshRepository.deleteAllInBatch()
        userRepository.deleteAllInBatch()
    }

    private fun user(role: Role = Role.ADMIN, active: Boolean = true, email: String = "${UUID.randomUUID()}@exemplo.test", now: Instant = Instant.now()): User {
        val user = User.create("Usuário Fictício", email, passwords.hash(password), role, null, now)
        user.active = active
        return users.save(user)
    }

    private fun call(method: String, path: String, token: String? = null, body: Any? = null): MvcResult {
        val builder = request(HttpMethod.valueOf(method), "/api/v1$path").contextPath("/api/v1")
        token?.let { builder.header("Authorization", "Bearer $it") }
        body?.let { builder.contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(it)) }
        return mvc.perform(builder).andReturn()
    }

    @Suppress("UNCHECKED_CAST")
    private fun json(result: MvcResult): Map<String, Any?> = mapper.readValue(result.response.contentAsString, Map::class.java) as Map<String, Any?>
    @Suppress("UNCHECKED_CAST")
    private fun data(result: MvcResult): Map<String, Any?> = json(result)["data"] as Map<String, Any?>
    @Suppress("UNCHECKED_CAST")
    private fun error(result: MvcResult): Map<String, Any?> = json(result)["error"] as Map<String, Any?>
    @Suppress("UNCHECKED_CAST")
    private fun details(result: MvcResult): Map<String, Any?> = error(result)["details"] as Map<String, Any?>
    private fun status(result: MvcResult, expected: Int) {
        assertEquals(expected, result.response.status, result.response.contentAsString)
    }
    private fun failure(result: MvcResult, expected: Int, code: String) {
        status(result, expected)
        assertEquals(false, json(result)["success"])
        assertEquals(code, error(result)["code"])
    }
    private fun login(user: User, email: String = user.email, secret: String = password): MvcResult =
        call("POST", "/auth/login", body = mapOf("email" to email, "password" to secret))
    private fun token(user: User): String {
        val result = login(user)
        status(result, 200)
        return data(result)["token"] as String
    }
    private fun newUser(email: String = "${UUID.randomUUID()}@exemplo.test", secret: String = password): Map<String, Any> =
        mapOf("name" to "Novo Fictício", "email" to email, "password" to secret, "role" to "MANAGER")
    private fun refresh(value: String) = call("POST", "/auth/refresh", body = mapOf("refreshToken" to value))

    @Test fun `criterio login valido devolve oito campos na ordem`() {
        val account = user()
        val result = login(account)
        status(result, 200)
        val data = data(result)
        assertEquals(listOf("token", "refreshToken", "type", "userId", "name", "email", "role", "profileImageUrl"), data.keys.toList())
        assertEquals("Bearer", data["type"])
        assertEquals(account.id.toString(), data["userId"])
        assertEquals(account.name, data["name"])
        assertEquals(account.email, data["email"])
        assertEquals("ADMIN", data["role"])
        assertNull(data["profileImageUrl"])
        assertNull(json(result)["message"])
    }

    @Test fun `criterio login invalido retorna 401 INVALID_CREDENTIALS sem validar tamanho de senha`() {
        val account = user()
        failure(login(account, secret = "x"), 401, "INVALID_CREDENTIALS")
        failure(call("POST", "/auth/login", body = mapOf("email" to "ausente@exemplo.test", "password" to password)), 401, "INVALID_CREDENTIALS")
    }

    @Test fun `criterio usuario inativo retorna 401 INVALID_CREDENTIALS`() {
        failure(login(user(active = false)), 401, "INVALID_CREDENTIALS")
    }

    @Test fun `criterio sem token ou token invalido retorna UNAUTHORIZED Nao autenticado`() {
        for (token in listOf(null, "invalido")) {
            val result = call("GET", "/users", token)
            failure(result, 401, "UNAUTHORIZED")
            assertEquals("Não autenticado", error(result)["message"])
        }
    }

    @Test fun `criterio refresh valido tem tres campos rotaciona e rejeita reutilizacao`() {
        val original = data(login(user()))["refreshToken"] as String
        val result = refresh(original)
        status(result, 200)
        assertEquals(listOf("token", "refreshToken", "type"), data(result).keys.toList())
        assertEquals("Bearer", data(result)["type"])
        assertNotEquals(original, data(result)["refreshToken"])
        failure(refresh(original), 401, "TOKEN_INVALID")
        status(refresh(data(result)["refreshToken"] as String), 200)
        status(call("GET", "/users/me", data(result)["token"] as String), 200)
    }

    @Test fun `criterio refresh invalido retorna 401 TOKEN_INVALID`() {
        failure(refresh("invalido"), 401, "TOKEN_INVALID")
    }

    @Test fun `criterio access nao serve como refresh e refresh nao serve como access`() {
        val session = data(login(user()))
        failure(refresh(session["token"] as String), 401, "TOKEN_INVALID")
        failure(call("GET", "/users/me", session["refreshToken"] as String), 401, "UNAUTHORIZED")
    }

    @Test fun `criterio GET users me sem token retorna 401`() {
        failure(call("GET", "/users/me"), 401, "UNAUTHORIZED")
    }

    @Test fun `criterio permissao ausente retorna ACCESS_DENIED com details null`() {
        val result = call("GET", "/permissions", token(user(Role.MANAGER)))
        failure(result, 403, "ACCESS_DENIED")
        assertTrue(error(result).containsKey("details"))
        assertNull(error(result)["details"])
        assertEquals("Você não tem permissão para acessar este recurso.", error(result)["message"])
    }

    @Test fun `criterio senha e hash nunca aparecem em respostas nem logs nem toString de requests`(output: CapturedOutput) {
        val account = user()
        val auth = login(account)
        val access = data(auth)["token"] as String
        val results = listOf(auth, call("GET", "/users/me", access), call("GET", "/users/${account.id}", access), call("GET", "/users", access), call("POST", "/users", access, newUser()))
        for (result in results) {
            val body = result.response.contentAsString
            assertFalse(body.contains(password))
            assertFalse(body.contains(account.passwordHash))
            assertFalse(body.contains("password", ignoreCase = true))
        }
        val secrets = listOf(
            com.nsp.dashboard.identity.adapter.rest.request.LoginRequest(account.email, password),
            com.nsp.dashboard.identity.adapter.rest.request.CreateUserRequest("Nome", account.email, password, Role.MANAGER),
            com.nsp.dashboard.identity.adapter.rest.request.ChangePasswordRequest(password),
            com.nsp.dashboard.identity.adapter.rest.request.RefreshTokenRequest(password),
        )
        secrets.forEach { assertFalse(it.toString().contains(password)) }
        assertFalse(output.all.contains(password))
        assertFalse(output.all.contains(account.passwordHash))
    }

    @Test fun `criterio nove permissoes ADMIN catalogo tem 76 ADMIN 76 MANAGER 63 COLLABORATOR 6 diferenca exata`() {
        val admin = token(user())
        val result = call("GET", "/permissions?size=200", admin)
        status(result, 200)
        assertEquals(76, (data(result)["content"] as List<*>).size)
        assertEquals(76, (data(result)["totalElements"] as Number).toInt())
        val a = permissions.findNamesByRole(Role.ADMIN)
        val m = permissions.findNamesByRole(Role.MANAGER)
        assertEquals(76, a.size)
        assertEquals(63, m.size)
        assertEquals(adminOnly + setOf("MONITORING_DISTRIBUTION_MANAGE", "MONITORING_SEND", "XRAY_MANAGE", "ACCESS_MANAGE"), a - m)
        assertTrue(a.containsAll(m))
        for (role in Role.entries) {
            val rolePermissions = call("GET", "/roles/$role/permissions", admin)
            status(rolePermissions, 200)
            assertTrue(json(rolePermissions)["data"] is List<*>)
            assertEquals(when (role) { Role.ADMIN -> 76; Role.MANAGER -> 63; Role.COLLABORATOR -> 6 }, (json(rolePermissions)["data"] as List<*>).size)
        }
    }

    @Test fun `criterio MANAGER recebe 403 nas sete rotas identity restritas`() {
        val access = token(user(Role.MANAGER))
        val target = user()
        val permission = permissions.findByRole(Role.ADMIN).first().id
        val routes = listOf(
            Triple("GET", "/permissions", "PERMISSION_VIEW"),
            Triple("GET", "/roles", "ROLE_VIEW"),
            Triple("GET", "/roles/ADMIN/permissions", "ROLE_PERMISSION_VIEW"),
            Triple("DELETE", "/users/${target.id}", "USER_DELETE"),
            Triple("PUT", "/roles/ADMIN/permissions/$permission", "ROLE_PERMISSION_UPDATE"),
            Triple("DELETE", "/roles/ADMIN/permissions/$permission", "ROLE_PERMISSION_DELETE"),
            Triple("POST", "/users", "USER_CREATE"),
        )
        for ((method, path, required) in routes) {
            val result = call(method, path, access, if (method == "POST") newUser() else null)
            failure(result, 403, "ACCESS_DENIED")
            assertNull(error(result)["details"], "$method $path exige $required")
        }
    }

    @Test fun `criterio PUT password retorna 204 e nova senha autentica e revoga refresh`() {
        val account = user(Role.MANAGER)
        val session = data(login(account))
        val newPassword = "nova-senha-ficticia"
        val result = call("PUT", "/users/${account.id}/password", session["token"] as String, mapOf("newPassword" to newPassword))
        status(result, 204)
        assertEquals("", result.response.contentAsString)
        status(login(account, secret = newPassword), 200)
        failure(login(account), 401, "INVALID_CREDENTIALS")
        failure(refresh(session["refreshToken"] as String), 401, "TOKEN_INVALID")
    }

    @Test fun `criterio colecao roles permissions so aceita GET e POST retorna 405 supportedMethods`() {
        val access = token(user())
        status(call("GET", "/roles/ADMIN/permissions", access), 200)
        val result = call("POST", "/roles/ADMIN/permissions", access, emptyMap<String, String>())
        failure(result, 405, "METHOD_NOT_ALLOWED")
        assertEquals(listOf("GET"), details(result)["supportedMethods"])
    }

    @Test fun `criterio ordem validacao 400 antes de autorizacao 403 em POST users`() {
        val access = token(user(Role.MANAGER))
        val body = newUser().toMutableMap().apply { this["name"] = "   " }
        failure(call("POST", "/users", access, body), 400, "VALIDATION_ERROR")
    }

    @Test fun `criterio ordem autorizacao 403 antes de existencia 404 em DELETE users`() {
        failure(call("DELETE", "/users/${UUID.randomUUID()}", token(user(Role.MANAGER))), 403, "ACCESS_DENIED")
    }

    @Test fun `criterio email duplicado retorna 409 USER_ALREADY_EXISTS`() {
        val admin = token(user())
        val existing = user(Role.MANAGER)
        failure(call("POST", "/users", admin, newUser(existing.email)), 409, "USER_ALREADY_EXISTS")
    }

    @Test fun `criterio D2 login email maiusculo funciona`() {
        val account = user(Role.MANAGER)
        status(login(account, email = account.email.uppercase()), 200)
    }

    @Test fun `criterio D2 criar email com caixa diferente retorna 409`() {
        val access = token(user())
        val existing = user(Role.MANAGER, email = "a@exemplo.test")
        failure(call("POST", "/users", access, newUser(existing.email.uppercase())), 409, "USER_ALREADY_EXISTS")
    }

    @Test fun `criterio DELETE users soft continua na listagem inativo nao autentica`() {
        val access = token(user())
        val target = user(Role.MANAGER)
        val session = data(login(target))
        val result = call("DELETE", "/users/${target.id}", access)
        status(result, 204)
        assertEquals("", result.response.contentAsString)
        val listed = data(call("GET", "/users?size=200", access))["content"] as List<*>
        val retained = listed.map { it as Map<*, *> }.single { it["id"] == target.id.toString() }
        assertEquals(false, retained["active"])
        failure(login(target), 401, "INVALID_CREDENTIALS")
        failure(call("GET", "/users/me", session["token"] as String), 401, "UNAUTHORIZED")
        failure(refresh(session["refreshToken"] as String), 401, "TOKEN_INVALID")
    }

    @Test fun `criterio revogar vale na proxima requisicao e conceder restaura por item 204`() {
        val admin = token(user())
        val manager = token(user(Role.MANAGER))
        val permission = permissions.findByRole(Role.MANAGER).single { it.name == "USER_VIEW" }
        status(call("GET", "/users", manager), 200)
        try {
            val revoked = call("DELETE", "/roles/MANAGER/permissions/${permission.id}", admin)
            status(revoked, 204)
            assertEquals("", revoked.response.contentAsString)
            val denied = call("GET", "/users", manager)
            failure(denied, 403, "ACCESS_DENIED")
            assertNull(error(denied)["details"])
            val granted = call("PUT", "/roles/MANAGER/permissions/${permission.id}", admin)
            status(granted, 204)
            assertEquals("", granted.response.contentAsString)
            status(call("GET", "/users", manager), 200)
        } finally { permissions.grant(Role.MANAGER, permission.id) }
    }

    @Test fun `criterio MANAGER nao pode se promover ADMIN`() {
        val manager = user(Role.MANAGER)
        failure(call("PATCH", "/users/${manager.id}", token(manager), mapOf("role" to "ADMIN")), 403, "ACCESS_DENIED")
        assertEquals(Role.MANAGER, users.findById(manager.id)?.role)
    }

    @Test fun `criterio MANAGER nao troca senha de ADMIN`() {
        val manager = token(user(Role.MANAGER))
        val admin = user()
        failure(call("PUT", "/users/${admin.id}/password", manager, mapOf("newPassword" to "senha-invasora")), 403, "ACCESS_DENIED")
        status(login(admin), 200)
    }

    @Test fun `criterio envelope sucesso e erro na ordem e X Request Id correlacionado`() {
        val ok = login(user())
        assertEquals(listOf("data", "message", "success"), json(ok).keys.toList())
        assertEquals(true, json(ok)["success"])
        val result = call("GET", "/users/me")
        assertEquals(listOf("success", "error"), json(result).keys.toList())
        assertEquals(listOf("code", "message", "details", "requestId", "timestamp"), error(result).keys.toList())
        assertEquals(result.response.getHeader("X-Request-Id"), error(result)["requestId"])
        UUID.fromString(error(result)["requestId"] as String)
        Instant.parse(error(result)["timestamp"] as String)
    }

    @Test fun `criterio campo obrigatorio ausente retorna BAD_REQUEST details null`() {
        val access = token(user())
        for (field in listOf("name", "email", "password", "role")) {
            val result = call("POST", "/users", access, newUser().filterKeys { it != field })
            failure(result, 400, "BAD_REQUEST")
            assertNull(error(result)["details"])
        }
        failure(call("POST", "/auth/login", body = mapOf("email" to "ausente@exemplo.test")), 400, "BAD_REQUEST")
        failure(call("POST", "/auth/refresh", body = emptyMap<String, String>()), 400, "BAD_REQUEST")
    }

    @Test fun `criterio senha sete caracteres retorna VALIDATION_ERROR campo password mensagem exata`() {
        val result = call("POST", "/users", token(user()), newUser(secret = "1234567"))
        failure(result, 400, "VALIDATION_ERROR")
        assertEquals(listOf(mapOf("field" to "password", "message" to "senha deve ter entre 8 e 128 caracteres")), details(result)["fields"])
    }

    @Test fun `criterio D3 validacao nome email senha enum e um erro por campo`() {
        val access = token(user())
        val invalid = listOf(
            "name" to "", "name" to "   ", "name" to "x".repeat(121),
            "email" to "a@b", "email" to "a@@exemplo.test", "email" to "a".repeat(310) + "@exemplo.test",
            "password" to "x".repeat(129),
        )
        for ((field, value) in invalid) {
            val result = call("POST", "/users", access, newUser().toMutableMap().apply { this[field] = value })
            failure(result, 400, "VALIDATION_ERROR")
            val fields = details(result)["fields"] as List<*>
            assertEquals(1, fields.size)
            assertEquals(field, (fields.single() as Map<*, *>)["field"])
        }
        val role = call("POST", "/users", access, newUser().toMutableMap().apply { this["role"] = "INVALID" })
        failure(role, 400, "BAD_REQUEST")
        assertNull(error(role)["details"])
    }

    @Test fun `criterio D3 limites validos nome 120 senha 8 e 128 e newPassword`() {
        val access = token(user())
        for (size in listOf(8, 128)) {
            val email = "${UUID.randomUUID()}@exemplo.test"
            val secret = "á".repeat(size)
            val body = newUser(email, secret).toMutableMap().apply { this["name"] = "n".repeat(120) }
            val created = call("POST", "/users", access, body)
            status(created, 201)
            val login = call("POST", "/auth/login", body = mapOf("email" to email, "password" to secret))
            status(login, 200)
            val id = data(created)["id"]
            val changed = "b".repeat(size)
            status(call("PUT", "/users/$id/password", access, mapOf("newPassword" to changed)), 204)
            status(call("POST", "/auth/login", body = mapOf("email" to email, "password" to changed)), 200)
        }
        val id = user(Role.MANAGER).id
        for (size in listOf(7, 129)) {
            val result = call("PUT", "/users/$id/password", access, mapOf("newPassword" to "x".repeat(size)))
            failure(result, 400, "VALIDATION_ERROR")
            assertEquals(listOf(mapOf("field" to "newPassword", "message" to "senha deve ter entre 8 e 128 caracteres")), details(result)["fields"])
        }
    }

    @Test fun `criterio criacao 201 atualizacao 200 usuario na ordem e mensagens exatas`() {
        val author = user()
        val access = token(author)
        val created = call("POST", "/users", access, newUser())
        status(created, 201)
        assertEquals(userFields, data(created).keys.toList())
        assertEquals("Usuário criado com sucesso", json(created)["message"])
        assertEquals(author.id.toString(), data(created)["createdBy"])
        val id = data(created)["id"]
        val updated = call("PATCH", "/users/$id", access, mapOf("name" to "Nome Atualizado"))
        status(updated, 200)
        assertEquals("Usuário atualizado com sucesso", json(updated)["message"])
        assertEquals("Nome Atualizado", data(updated)["name"])
        assertEquals(userFields, data(call("GET", "/users/$id", access)).keys.toList())
        assertEquals(userFields - "lastAccessAt" + "screens" + "lastAccessAt", data(call("GET", "/users/me", access)).keys.toList())
    }

    @Test fun `criterio paginas sete campos roles strings permissoes na ordem sortOrder usuarios createdAt id`() {
        val sameTime = Instant.parse("2026-01-01T00:00:00Z")
        val first = user(now = sameTime)
        val second = user(Role.MANAGER, now = sameTime)
        val access = token(first)
        val pages = listOf("/users", "/roles", "/permissions")
        for (path in pages) {
            val page = data(call("GET", "$path?size=200", access))
            assertEquals(listOf("content", "page", "size", "totalElements", "totalPages", "first", "last"), page.keys.toList())
            assertEquals(0, page["page"])
            assertEquals(200, page["size"])
            assertEquals(true, page["first"])
            assertEquals(true, page["last"])
        }
        assertEquals(listOf("ADMIN", "MANAGER", "COLLABORATOR"), data(call("GET", "/roles", access))["content"])
        val catalog = (data(call("GET", "/permissions?size=200", access))["content"] as List<*>).map { it as Map<*, *> }
        assertEquals(permissionFields, catalog.first().keys.toList())
        assertEquals(permissions.findByRole(Role.ADMIN).map { it.id.toString() }, catalog.map { it["id"] })
        val expected = listOf(first, second).sortedWith(compareBy<User> { it.createdAt }.thenBy { it.id.toString() })
        val listed = (data(call("GET", "/users?size=200", access))["content"] as List<*>).map { it as Map<*, *> }
        assertEquals(expected.map { it.id.toString() }, listed.map { it["id"] })
    }
}
