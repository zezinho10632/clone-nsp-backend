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
    @org.springframework.beans.factory.annotation.Value("\${nsp.security.jwt-secret}") lateinit var jwtSecret: String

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

    private fun call(method: String, path: String, token: String? = null, body: Any? = null, headers: Map<String, String> = emptyMap()): MvcResult {
        val builder = request(HttpMethod.valueOf(method), "/api/v1$path").contextPath("/api/v1")
        token?.let { builder.header("Authorization", "Bearer $it") }
        headers.forEach { (name, value) -> builder.header(name, value) }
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

    @Test fun `criterio nove permissoes ADMIN catalogo tem 80 ADMIN 80 MANAGER 63 COLLABORATOR 6 diferenca exata`() {
        val admin = token(user())
        val result = call("GET", "/permissions?size=200", admin)
        status(result, 200)
        assertEquals(80, (data(result)["content"] as List<*>).size)
        assertEquals(80, (data(result)["totalElements"] as Number).toInt())
        val a = permissions.findNamesByRole(Role.ADMIN)
        val m = permissions.findNamesByRole(Role.MANAGER)
        assertEquals(80, a.size)
        assertEquals(63, m.size)
        assertEquals(adminOnly + setOf("MONITORING_DISTRIBUTION_MANAGE", "MONITORING_SEND", "XRAY_MANAGE", "ACCESS_MANAGE",
            "SURGERY_MONTH_DELETE", "BIRTH_MONTH_DELETE", "ASSISTANT_REQUEST_MANAGE", "DASHBOARD_GOALS_MANAGE"), a - m)
        assertTrue(a.containsAll(m))
        for (role in Role.entries) {
            val rolePermissions = call("GET", "/roles/$role/permissions", admin)
            status(rolePermissions, 200)
            assertTrue(json(rolePermissions)["data"] is List<*>)
            assertEquals(when (role) { Role.ADMIN -> 80; Role.MANAGER -> 63; Role.COLLABORATOR -> 6 }, (json(rolePermissions)["data"] as List<*>).size)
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

    // Regra nossa (13/11/2026): quem troca a própria senha continua no aparelho em que trocou; os outros caem na hora.
    @Test fun `criterio PUT password propria retorna 204 nova senha autentica mantem este aparelho e derruba os outros`() {
        val account = user(Role.MANAGER)
        val elsewhere = data(login(account))
        val session = data(login(account))
        val newPassword = "nova-senha-ficticia"
        val result = call("PUT", "/users/${account.id}/password", session["token"] as String, mapOf("newPassword" to newPassword))
        status(result, 204)
        assertEquals("", result.response.contentAsString)
        status(login(account, secret = newPassword), 200)
        failure(login(account), 401, "INVALID_CREDENTIALS")
        failure(call("GET", "/users/me", elsewhere["token"] as String), 401, "UNAUTHORIZED")
        failure(refresh(elsewhere["refreshToken"] as String), 401, "TOKEN_INVALID")
        status(call("GET", "/users/me", session["token"] as String), 200)
        status(refresh(session["refreshToken"] as String), 200)
    }

    @Test fun `criterio PUT password de outra conta derruba todos os aparelhos dela na hora`() {
        val admin = token(user())
        val target = user(Role.MANAGER)
        val sessions = listOf(data(login(target)), data(login(target)))
        status(call("PUT", "/users/${target.id}/password", admin, mapOf("newPassword" to "nova-senha-ficticia")), 204)
        for (session in sessions) {
            failure(call("GET", "/users/me", session["token"] as String), 401, "UNAUTHORIZED")
            failure(refresh(session["refreshToken"] as String), 401, "TOKEN_INVALID")
        }
        status(call("GET", "/users/me", admin), 200)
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

    // ---- Dispositivos conectados (13/11/2026): regra nossa, não existe no sistema analisado. ----
    private val sessionFields = listOf("id", "userId", "userName", "userEmail", "userRole", "device", "deviceId", "userAgent", "ip", "createdAt", "lastSeenAt", "expiresAt", "current")
    private val tablet = mapOf("User-Agent" to "Mozilla/5.0 (Linux; Android 14; SM-X210) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36", "X-Forwarded-For" to "203.0.113.7, 10.0.0.1")
    private val desktop = mapOf("User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36", "CF-Connecting-IP" to "198.51.100.9", "X-Forwarded-For" to "10.0.0.2")
    private fun loginOn(user: User, device: Map<String, String>, deviceId: String? = null): Map<String, Any?> {
        val result = call("POST", "/auth/login", body = mapOf("email" to user.email, "password" to password, "deviceId" to deviceId), headers = device)
        status(result, 200)
        return data(result)
    }
    @Suppress("UNCHECKED_CAST")
    private fun sessions(path: String, token: String): List<Map<String, Any?>> {
        val result = call("GET", path, token)
        status(result, 200)
        return json(result)["data"] as List<Map<String, Any?>>
    }

    @Test fun `criterio sessoes login registra o aparelho e a propria pessoa ve os seus com o atual marcado`() {
        val account = user(Role.COLLABORATOR)
        val onTablet = loginOn(account, tablet, "tablet-ficticio-01")
        val onDesktop = loginOn(account, desktop, "desktop-ficticio-01")
        val mine = sessions("/users/me/sessions", onTablet["token"] as String)
        assertEquals(2, mine.size)
        assertEquals(sessionFields, mine.first().keys.toList())
        val here = mine.single { it["current"] == true }
        assertEquals("Chrome · tablet Android", here["device"]); assertEquals("tablet-ficticio-01", here["deviceId"])
        // Atrás de proxy: vale o primeiro endereço do X-Forwarded-For; com Cloudflare, o CF-Connecting-IP tem prioridade.
        assertEquals("203.0.113.7", here["ip"]); assertEquals(tablet["User-Agent"], here["userAgent"])
        val other = mine.single { it["current"] == false }
        assertEquals("Chrome · Windows", other["device"]); assertEquals("198.51.100.9", other["ip"]); assertEquals("desktop-ficticio-01", other["deviceId"])
        assertTrue(mine.all { it["userId"] == account.id.toString() && it["userEmail"] == account.email && it["userRole"] == "COLLABORATOR" })
        // Cai após 7 dias sem uso (a validade do refresh), dentro do teto de 30.
        val idle = java.time.Duration.between(Instant.parse(here["createdAt"] as String), Instant.parse(here["expiresAt"] as String))
        // O banco guarda microssegundos: a diferença para 7 dias exatos fica abaixo de 1 segundo.
        assertTrue(idle.minus(java.time.Duration.ofDays(7)).abs() < java.time.Duration.ofSeconds(1), "$idle")
        assertEquals(true, sessions("/users/me/sessions", onDesktop["token"] as String).single { it["deviceId"] == "desktop-ficticio-01" }["current"])
        // O colaborador não vê os dispositivos dos outros.
        failure(call("GET", "/sessions", onTablet["token"] as String), 403, "ACCESS_DENIED")
        failure(call("GET", "/users/me/sessions"), 401, "UNAUTHORIZED")
    }

    @Test fun `criterio sessoes encerrar um aparelho vale na requisicao seguinte e nao afeta os outros`() {
        val admin = user()
        val adminSession = loginOn(admin, desktop)
        val target = user(Role.COLLABORATOR)
        val onTablet = loginOn(target, tablet, "tablet-ficticio-01")
        val onDesktop = loginOn(target, desktop)
        val listed = sessions("/sessions?userId=${target.id}", adminSession["token"] as String)
        assertEquals(2, listed.size)
        assertTrue(listed.none { it["current"] == true })
        val victim = listed.single { it["deviceId"] == "tablet-ficticio-01" }

        status(call("GET", "/users/me", onTablet["token"] as String), 200)
        val revoked = call("DELETE", "/sessions/${victim["id"]}", adminSession["token"] as String)
        status(revoked, 204)
        assertEquals("", revoked.response.contentAsString)
        // O token de acesso do aparelho encerrado ainda não venceu, e mesmo assim deixa de valer.
        failure(call("GET", "/users/me", onTablet["token"] as String), 401, "UNAUTHORIZED")
        failure(refresh(onTablet["refreshToken"] as String), 401, "TOKEN_INVALID")
        status(call("GET", "/users/me", onDesktop["token"] as String), 200)
        status(refresh(onDesktop["refreshToken"] as String), 200)
        status(call("GET", "/users/me", adminSession["token"] as String), 200)
        assertEquals(1, sessions("/sessions?userId=${target.id}", adminSession["token"] as String).size)
        assertEquals(
            listOf("Encerrou sessão de Usuário Fictício: Chrome · tablet Android"),
            jdbc.queryForList("SELECT details FROM audit_logs WHERE action = 'SESSION_REVOKE' AND user_id = ?", String::class.java, admin.id),
        )
        // Repetir é inofensivo; sessão inexistente é 404.
        status(call("DELETE", "/sessions/${victim["id"]}", adminSession["token"] as String), 204)
        failure(call("DELETE", "/sessions/${UUID.randomUUID()}", adminSession["token"] as String), 404, "NOT_FOUND")
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE action = 'SESSION_REVOKE' AND user_id = ?", Int::class.java, admin.id))
    }

    @Test fun `criterio sessoes tirar a conta de todos os aparelhos e listar todos os conectados`() {
        val admin = user()
        val adminSession = loginOn(admin, desktop)
        val target = user(Role.COLLABORATOR)
        val open = listOf(loginOn(target, tablet), loginOn(target, desktop))
        val all = sessions("/sessions", adminSession["token"] as String)
        assertEquals(3, all.size)
        assertEquals(setOf(admin.id.toString(), target.id.toString()), all.map { it["userId"] }.toSet())
        assertEquals(admin.id.toString(), all.single { it["current"] == true }["userId"])

        status(call("DELETE", "/users/${target.id}/sessions", adminSession["token"] as String), 204)
        for (session in open) {
            failure(call("GET", "/users/me", session["token"] as String), 401, "UNAUTHORIZED")
            failure(refresh(session["refreshToken"] as String), 401, "TOKEN_INVALID")
        }
        assertEquals(listOf(admin.id.toString()), sessions("/sessions", adminSession["token"] as String).map { it["userId"] })
        // A senha não mudou: a pessoa entra de novo normalmente.
        status(login(target), 200)
        failure(call("DELETE", "/users/${UUID.randomUUID()}/sessions", adminSession["token"] as String), 404, "NOT_FOUND")
    }

    @Test fun `criterio sessoes gestor nao ve nem encerra aparelho de ADMIN e colaborador nao gere sessoes alheias`() {
        val admin = user()
        val adminSession = loginOn(admin, desktop)
        val manager = loginOn(user(Role.MANAGER), desktop)
        val collaborator = user(Role.COLLABORATOR)
        val collaboratorSession = loginOn(collaborator, tablet)
        val adminSessionId = sessions("/users/me/sessions", adminSession["token"] as String).single()["id"]
        val collaboratorSessionId = sessions("/users/me/sessions", collaboratorSession["token"] as String).single()["id"]

        val seenByManager = sessions("/sessions", manager["token"] as String)
        assertEquals(setOf("MANAGER", "COLLABORATOR"), seenByManager.map { it["userRole"] }.toSet())
        assertTrue(sessions("/sessions?userId=${admin.id}", manager["token"] as String).isEmpty())
        failure(call("DELETE", "/sessions/$adminSessionId", manager["token"] as String), 403, "ACCESS_DENIED")
        failure(call("DELETE", "/users/${admin.id}/sessions", manager["token"] as String), 403, "ACCESS_DENIED")
        status(call("GET", "/users/me", adminSession["token"] as String), 200)

        // Colaborador: sem USER_UPDATE não gere sessões; pela rota própria, a sessão de outra pessoa "não existe".
        failure(call("DELETE", "/sessions/$adminSessionId", collaboratorSession["token"] as String), 403, "ACCESS_DENIED")
        failure(call("DELETE", "/users/${admin.id}/sessions", collaboratorSession["token"] as String), 403, "ACCESS_DENIED")
        failure(call("DELETE", "/users/me/sessions/$adminSessionId", collaboratorSession["token"] as String), 404, "NOT_FOUND")
        status(call("GET", "/users/me", adminSession["token"] as String), 200)

        // O gestor encerra a sessão de um colaborador.
        status(call("DELETE", "/sessions/$collaboratorSessionId", manager["token"] as String), 204)
        failure(call("GET", "/users/me", collaboratorSession["token"] as String), 401, "UNAUTHORIZED")
    }

    @Test fun `criterio sessoes a propria pessoa encerra outro aparelho sai dos outros e sai deste`() {
        val account = user(Role.COLLABORATOR)
        val here = loginOn(account, tablet, "tablet-ficticio-01")
        val second = loginOn(account, desktop, "desktop-ficticio-01")
        val third = loginOn(account, desktop, "desktop-ficticio-02")
        val token = here["token"] as String
        val secondId = sessions("/users/me/sessions", token).single { it["deviceId"] == "desktop-ficticio-01" }["id"]

        status(call("DELETE", "/users/me/sessions/$secondId", token), 204)
        failure(call("GET", "/users/me", second["token"] as String), 401, "UNAUTHORIZED")
        status(call("GET", "/users/me", third["token"] as String), 200)

        status(call("DELETE", "/users/me/sessions", token), 204)
        failure(call("GET", "/users/me", third["token"] as String), 401, "UNAUTHORIZED")
        failure(refresh(third["refreshToken"] as String), 401, "TOKEN_INVALID")
        assertEquals(listOf(true), sessions("/users/me/sessions", token).map { it["current"] })
        assertEquals(
            listOf("Encerrou a própria sessão em outro aparelho: Chrome · Windows", "Encerrou as próprias sessões nos outros aparelhos (1)"),
            jdbc.queryForList("SELECT details FROM audit_logs WHERE action = 'SESSION_REVOKE' AND user_id = ? ORDER BY created_at", String::class.java, account.id),
        )

        // "Sair": o aparelho apresenta o seu refresh (sem access: pode já ter vencido) e a sessão dele acaba no servidor.
        val out = call("POST", "/auth/logout", body = mapOf("refreshToken" to here["refreshToken"]))
        status(out, 204)
        assertEquals("", out.response.contentAsString)
        failure(call("GET", "/users/me", token), 401, "UNAUTHORIZED")
        failure(refresh(here["refreshToken"] as String), 401, "TOKEN_INVALID")
        // Sair de novo, ou com um refresh qualquer, responde igual e não derruba ninguém.
        val again = login(account)
        status(call("POST", "/auth/logout", body = mapOf("refreshToken" to here["refreshToken"])), 204)
        status(call("POST", "/auth/logout", body = mapOf("refreshToken" to "invalido")), 204)
        failure(call("POST", "/auth/logout", body = emptyMap<String, String>()), 400, "BAD_REQUEST")
        status(call("GET", "/users/me", data(again)["token"] as String), 200)
    }

    @Test fun `criterio sessoes renovacao continua a mesma sessao e atualiza uso e aparelho`() {
        val account = user(Role.COLLABORATOR)
        val first = loginOn(account, tablet)
        val before = sessions("/users/me/sessions", first["token"] as String).single()
        assertNull(before["deviceId"])
        val renewed = call("POST", "/auth/refresh", body = mapOf("refreshToken" to first["refreshToken"], "deviceId" to "tablet-ficticio-01"), headers = desktop)
        status(renewed, 200)
        assertEquals(listOf("token", "refreshToken", "type"), data(renewed).keys.toList())
        val after = sessions("/users/me/sessions", data(renewed)["token"] as String).single()
        assertEquals(before["id"], after["id"]); assertEquals(before["createdAt"], after["createdAt"])
        assertEquals(true, after["current"])
        assertEquals("Chrome · Windows", after["device"]); assertEquals("198.51.100.9", after["ip"]); assertEquals("tablet-ficticio-01", after["deviceId"])
        assertFalse(Instant.parse(after["lastSeenAt"] as String).isBefore(Instant.parse(before["lastSeenAt"] as String)))
        // O access anterior é da mesma sessão e segue valendo até vencer.
        status(call("GET", "/users/me", first["token"] as String), 200)
    }

    @Test fun `criterio sessoes teto de duracao limita o refresh e sessao vencida pede login`() {
        val account = user(Role.COLLABORATOR)
        val session = loginOn(account, tablet)
        val id = sessions("/users/me/sessions", session["token"] as String).single()["id"] as String
        val created = jdbc.queryForMap("SELECT created_at, absolute_expires_at FROM user_sessions WHERE id = ?::uuid", id)
        val ceiling = (created["absolute_expires_at"] as java.sql.Timestamp).toInstant()
        assertEquals(java.time.Duration.ofDays(30), java.time.Duration.between((created["created_at"] as java.sql.Timestamp).toInstant(), ceiling))

        // Faltando 1 hora para o teto, o refresh novo vence no teto, não em 7 dias.
        jdbc.update("UPDATE user_sessions SET absolute_expires_at = now() + interval '1 hour' WHERE id = ?::uuid", id)
        val renewed = data(refresh(session["refreshToken"] as String))
        val expiry = Instant.parse(sessions("/users/me/sessions", renewed["token"] as String).single()["expiresAt"] as String)
        assertTrue(expiry.isBefore(Instant.now().plusSeconds(3601)) && expiry.isAfter(Instant.now().plusSeconds(3500)), "$expiry")

        // Passado o teto: nem o access nem o refresh valem; a pessoa entra de novo.
        jdbc.update("UPDATE user_sessions SET absolute_expires_at = now() - interval '1 second' WHERE id = ?::uuid", id)
        failure(call("GET", "/users/me", renewed["token"] as String), 401, "UNAUTHORIZED")
        failure(refresh(renewed["refreshToken"] as String), 401, "TOKEN_INVALID")
        status(login(account), 200)
    }

    @Test fun `criterio sessoes token de acesso sem sessao e recusado e a sessao de outra conta nao serve`() {
        val account = user(Role.COLLABORATOR)
        val other = user(Role.COLLABORATOR)
        val otherSessionId = UUID.fromString(sessions("/users/me/sessions", loginOn(other, tablet)["token"] as String).single()["id"] as String)
        // Emitido como antes desta versão (sem `sid`), com o mesmo segredo: assinatura válida, sessão ausente.
        val key = io.jsonwebtoken.security.Keys.hmacShaKeyFor(jwtSecret.toByteArray())
        fun forged(sid: UUID?) = io.jsonwebtoken.Jwts.builder().subject(account.email).id(UUID.randomUUID().toString()).claim("typ", "access")
            .apply { sid?.let { claim("sid", it.toString()) } }
            .expiration(java.util.Date.from(Instant.now().plusSeconds(600))).signWith(key, io.jsonwebtoken.Jwts.SIG.HS512).compact()
        failure(call("GET", "/users/me", forged(null)), 401, "UNAUTHORIZED")
        failure(call("GET", "/users/me", forged(UUID.randomUUID())), 401, "UNAUTHORIZED")
        failure(call("GET", "/users/me", forged(otherSessionId)), 401, "UNAUTHORIZED")
    }

    @Test fun `criterio reuso refresh reapresentado logo apos a troca e so recusado e a sessao segue`() {
        val account = user(Role.COLLABORATOR)
        val first = loginOn(account, tablet)
        val renewed = data(call("POST", "/auth/refresh", body = mapOf("refreshToken" to first["refreshToken"]), headers = tablet))
        // Duas abas renovando juntas, ou a rede repetindo o pedido: a segunda chega dentro da tolerância.
        failure(call("POST", "/auth/refresh", body = mapOf("refreshToken" to first["refreshToken"]), headers = tablet), 401, "TOKEN_INVALID")
        status(call("GET", "/users/me", renewed["token"] as String), 200)
        status(refresh(renewed["refreshToken"] as String), 200)
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE user_id = ? AND action = 'SESSION_REVOKE'", Int::class.java, account.id))
    }

    @Test fun `criterio reuso refresh trocado reapresentado depois da tolerancia encerra a sessao e fica na auditoria`() {
        val account = user(Role.COLLABORATOR)
        val copied = loginOn(account, tablet)
        val otherDevice = loginOn(account, desktop, "pc-ficticio-0001")
        val sessionId = sessions("/users/me/sessions", copied["token"] as String).single { it["current"] == true }["id"] as String
        // A pessoa segue usando o tablet: o refresh dela é trocado. Quem copiou o antigo aparece mais tarde, de outro lugar.
        val renewed = data(call("POST", "/auth/refresh", body = mapOf("refreshToken" to copied["refreshToken"]), headers = tablet))
        status(call("GET", "/users/me", renewed["token"] as String), 200)
        assertEquals(1, jdbc.update("UPDATE refresh_tokens SET rotated_at = now() - interval '31 seconds' WHERE user_id = ? AND rotated_at IS NOT NULL", account.id))
        failure(call("POST", "/auth/refresh", body = mapOf("refreshToken" to copied["refreshToken"]), headers = desktop), 401, "TOKEN_INVALID")

        // A sessão inteira cai: o access e o refresh novos deixam de valer na hora, e o aparelho some da lista.
        failure(call("GET", "/users/me", renewed["token"] as String), 401, "UNAUTHORIZED")
        failure(refresh(renewed["refreshToken"] as String), 401, "TOKEN_INVALID")
        val row = jdbc.queryForMap("SELECT revoked_at, revoked_by, revoke_reason FROM user_sessions WHERE id = ?::uuid", sessionId)
        assertNotNull(row["revoked_at"]); assertNull(row["revoked_by"]); assertEquals("TOKEN_REUSE", row["revoke_reason"])
        // Só aquela sessão: o outro aparelho da conta continua dentro, e a senha é a mesma.
        assertEquals(listOf("pc-ficticio-0001"), sessions("/users/me/sessions", otherDevice["token"] as String).map { it["deviceId"] })
        status(login(account), 200)

        val entry = jdbc.queryForList("SELECT user_email, user_name, resource, details FROM audit_logs WHERE user_id = ? AND action = 'SESSION_REVOKE'", account.id).single()
        assertEquals(account.email, entry["user_email"]); assertEquals("Session", entry["resource"])
        assertEquals(
            "Sessão de ${account.name} em Chrome · tablet Android encerrada pelo sistema: um token de renovação já trocado foi reapresentado " +
                "(pedido veio de Chrome · Windows, IP 198.51.100.9). Pode ser cópia da sessão.",
            entry["details"],
        )
        // Reapresentar de novo não acha sessão ativa: recusa sem outra entrada na auditoria.
        failure(refresh(copied["refreshToken"] as String), 401, "TOKEN_INVALID")
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE user_id = ? AND action = 'SESSION_REVOKE'", Int::class.java, account.id))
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
