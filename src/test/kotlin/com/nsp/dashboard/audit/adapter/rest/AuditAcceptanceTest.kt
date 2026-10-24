package com.nsp.dashboard.audit.adapter.rest

import com.nsp.dashboard.TestcontainersConfiguration
import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.*
import com.nsp.dashboard.identity.domain.*
import com.nsp.dashboard.identity.usecase.authorization.AuthenticatedUser
import com.nsp.dashboard.identity.usecase.port.*
import com.nsp.dashboard.organization.usecase.command.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.IllegalTransactionStateException
import org.springframework.transaction.support.TransactionTemplate
import tools.jackson.databind.ObjectMapper
import java.time.Instant
import java.util.UUID
import kotlin.test.*

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class AuditAcceptanceTest {
    @Autowired lateinit var mvc: MockMvc
    @Autowired lateinit var mapper: ObjectMapper
    @Autowired lateinit var users: UserRepositoryPort
    @Autowired lateinit var passwords: PasswordHasherPort
    @Autowired lateinit var jdbc: JdbcTemplate
    @Autowired lateinit var register: RegisterAuditEntryUseCase
    @Autowired lateinit var createSector: CreateSectorUseCase
    @Autowired lateinit var transactions: PlatformTransactionManager
    private lateinit var admin: String
    private lateinit var manager: String
    private lateinit var author: User
    private val secret = "senha-ficticia-123"

    @BeforeEach fun setup() {
        fun account(role: Role): Pair<User, String> {
            val u = users.save(User.create("Autor Fictício", "${UUID.randomUUID()}@exemplo.test", passwords.hash(secret), role, null, Instant.now()))
            val result = call("POST", "/auth/login", null, mapOf("email" to u.email, "password" to secret))
            status(result, 200)
            return u to (data(result)["token"] as String)
        }
        val a = account(Role.ADMIN); author = a.first; admin = a.second
        manager = account(Role.MANAGER).second
    }
    private fun call(method: String, path: String, token: String? = admin, body: Any? = null): MvcResult {
        val builder = request(HttpMethod.valueOf(method), "/api/v1$path").contextPath("/api/v1")
        token?.let { builder.header("Authorization", "Bearer $it") }
        body?.let { builder.contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(it)) }
        return mvc.perform(builder).andReturn()
    }
    @Suppress("UNCHECKED_CAST") private fun json(r: MvcResult) = mapper.readValue(r.response.contentAsString, Map::class.java) as Map<String, Any?>
    @Suppress("UNCHECKED_CAST") private fun data(r: MvcResult) = json(r)["data"] as Map<String, Any?>
    @Suppress("UNCHECKED_CAST") private fun error(r: MvcResult) = json(r)["error"] as Map<String, Any?>
    private fun status(r: MvcResult, expected: Int) = assertEquals(expected, r.response.status, r.response.contentAsString)
    @Suppress("UNCHECKED_CAST") private fun content(query: String = ""): List<Map<String, Any?>> {
        val r = call("GET", "/audit-logs?userEmail=${author.email}&size=200$query")
        status(r, 200)
        return data(r)["content"] as List<Map<String, Any?>>
    }
    private fun actor(block: () -> Unit) {
        val previous = SecurityContextHolder.getContext()
        val context = SecurityContextHolder.createEmptyContext()
        context.authentication = UsernamePasswordAuthenticationToken(AuthenticatedUser(author.id, author.email, author.name, author.role, emptySet()), null, emptyList())
        SecurityContextHolder.setContext(context)
        try { block() } finally { SecurityContextHolder.setContext(previous) }
    }
    private fun append(action: AuditAction = AuditAction.LOG, resource: String = "Sector", details: String = "Registro fictício", month: Int? = null, year: Int? = null, sector: String? = null): UUID {
        var id: UUID? = null
        actor { TransactionTemplate(transactions).executeWithoutResult {
            id = register.execute(RegisterAuditEntryInput(action, resource, details, month, year, sector)).id
        } }
        return id!!
    }
    private fun create(path: String, body: Map<String, Any>): String {
        val r = call("POST", path, body = body); status(r, 201)
        return data(r)["id"] as String
    }
    private fun sector(name: String = "Unidade Fictícia ${UUID.randomUUID()}") = create("/sectors", mapOf("name" to name))
    private fun count() = jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE user_id = ?", Int::class.java, author.id)!!

    @Test fun `criterio toda escrita identity organization gera entrada sem auditar login refresh`() {
        assertEquals(0, count())
        fun written(action: String, resource: String, expected: Int, block: () -> Unit) {
            val before = count(); block(); assertEquals(before + 1, count())
            assertEquals(expected, count())
            val last = content().first()
            assertEquals(action, last["action"]); assertEquals(resource, last["resource"])
            assertEquals(author.id.toString(), last["userId"])
        }
        var user = ""
        written("INSERT", "User", 1) { user = create("/users", mapOf("name" to "Alvo Fictício", "email" to "${UUID.randomUUID()}@exemplo.test", "password" to secret, "role" to "MANAGER")) }
        written("UPDATE", "User", 2) { status(call("PATCH", "/users/$user", body = mapOf("name" to "Alvo Renomeado")), 200) }
        written("PASSWORD_CHANGE", "User", 3) { status(call("PUT", "/users/$user/password", body = mapOf("newPassword" to "senha-nova-ficticia")), 204) }
        written("DELETE", "User", 4) { status(call("DELETE", "/users/$user"), 204) }
        val permission = jdbc.queryForObject("SELECT id FROM permissions WHERE name = 'AUDIT_LOG_VIEW'", UUID::class.java)!!
        written("ADD_PERMISSION", "RolePermission", 5) { status(call("PUT", "/roles/MANAGER/permissions/$permission"), 204) }
        try {
            written("REMOVE_PERMISSION", "RolePermission", 6) { status(call("DELETE", "/roles/MANAGER/permissions/$permission"), 204) }
        } finally { jdbc.update("DELETE FROM role_permissions WHERE role = 'MANAGER' AND permission_id = ?", permission) }
        var s = ""
        written("INSERT", "Sector", 7) { s = sector() }
        written("UPDATE", "Sector", 8) { status(call("PATCH", "/sectors/$s", body = mapOf("name" to "Renomeado Fictício ${UUID.randomUUID()}")), 200) }
        var period = ""
        written("BATCH_CREATE", "Period", 9) {
            val r = call("POST", "/periods", body = mapOf("years" to listOf(2030), "sectorIds" to listOf(s), "startMonth" to 1, "endMonth" to 1)); status(r, 200)
            period = (data(r)["createdIds"] as List<*>).first() as String
        }
        written("CLOSE", "Period", 10) { status(call("PATCH", "/periods/$period", body = mapOf("status" to "CLOSED")), 200) }
        written("REOPEN", "Period", 11) { status(call("PATCH", "/periods/$period", body = mapOf("status" to "OPEN")), 200) }
        written("DELETE", "Sector", 12) { status(call("DELETE", "/sectors/$s"), 204) }
        for ((path, resource) in listOf("classifications" to "Classification", "professional-categories" to "ProfessionalCategory")) {
            val before = count()
            var id = ""
            written("INSERT", resource, before + 1) { id = create("/$path", mapOf("name" to "Cadastro Fictício ${UUID.randomUUID()}")) }
            written("UPDATE", resource, before + 2) { status(call("PATCH", "/$path/$id", body = mapOf("name" to "Alterado Fictício ${UUID.randomUUID()}")), 200) }
            written("DELETE", resource, before + 3) { status(call("DELETE", "/$path/$id"), 204) }
        }
        val before = count()
        val login = call("POST", "/auth/login", null, mapOf("email" to author.email, "password" to secret)); status(login, 200)
        status(call("POST", "/auth/refresh", null, mapOf("refreshToken" to data(login)["refreshToken"])), 200)
        assertEquals(before, count())
    }

    @Test fun `criterio details legivel pt BR email alvo redigido sem senha token`() {
        val name = "Setor Fictício ${UUID.randomUUID()}"
        val s = sector(name)
        assertEquals("Criou setor: $name", content().first()["details"])
        status(call("POST", "/periods", body = mapOf("years" to listOf(2030), "sectorIds" to listOf(s), "startMonth" to 1, "endMonth" to 1)), 200)
        assertEquals("Criou 1 períodos, 0 ignorados, 0 falhas", content().first()["details"])
        status(call("DELETE", "/sectors/$s"), 204)
        assertEquals("Removeu setor: $name (exclusão em cascata)", content().first()["details"])
        val targetEmail = "${UUID.randomUUID()}@exemplo.test"
        val u = create("/users", mapOf("name" to "Alvo Fictício", "email" to targetEmail, "password" to secret, "role" to "MANAGER"))
        status(call("DELETE", "/users/$u"), 204)
        assertEquals("Removeu usuário: Alvo Fictício ([email])", content().first()["details"])
        append(resource = "User", details = "Atualizou usuário: Alvo ($targetEmail)")
        assertEquals("Atualizou usuário: Alvo ([email])", content().first()["details"])
        content().forEach {
            assertEquals(author.email, it["userEmail"])
            val details = it["details"] as String
            assertFalse(details.contains(targetEmail)); assertFalse(details.contains(secret)); assertFalse(details.contains(admin))
        }
    }

    @Test fun `criterio nenhuma rota altera apaga e trigger rejeita update delete`() {
        val id = append()
        val before = count()
        for (method in listOf("DELETE", "PUT", "PATCH")) {
            val r = call(method, "/audit-logs", body = mapOf("details" to "Alteração fictícia"))
            status(r, 405); assertEquals("METHOD_NOT_ALLOWED", error(r)["code"])
            assertEquals(listOf("GET"), (error(r)["details"] as Map<*, *>)["supportedMethods"])
        }
        status(call("GET", "/audit-logs/$id"), 404)
        for (sql in listOf("UPDATE audit_logs SET details = 'Alterado' WHERE id = ?", "DELETE FROM audit_logs WHERE id = ?")) {
            assertFailsWith<DataIntegrityViolationException> { jdbc.update(sql, id) }
        }
        assertEquals(before, count()); assertEquals("Registro fictício", content().first()["details"])
    }

    @Test fun `filtros combinados setor mes ano corrigidos paginacao ordem e forma real`() {
        val s = "Unidade Fictícia"
        val first = append(AuditAction.INSERT, month = 1, year = 2030, sector = s)
        val second = append(AuditAction.UPDATE, month = 2, year = 2030, sector = s)
        append(AuditAction.UPDATE, resource = "Period", month = 2, year = 2031, sector = "Outra Unidade Fictícia")
        val last = append(AuditAction.DELETE)
        assertEquals(listOf(last, second, first), content("&resource=Sector").map { UUID.fromString(it["id"] as String) })
        assertEquals(listOf(first.toString()), content("&month=1").map { it["id"] })
        assertEquals(2, content("&year=2030").size)
        assertEquals(2, content("&sectorName=$s").size)
        assertEquals(listOf(second.toString()), content("&action=UPDATE&resource=Sector&sectorName=$s&month=2&year=2030").map { it["id"] })
        assertTrue(content("&action=DESCONHECIDA").isEmpty())
        assertTrue(content("&month=12&year=2099").isEmpty())
        val r = call("GET", "/audit-logs?userEmail=${author.email}&size=1&page=1"); status(r, 200)
        assertEquals(listOf("data", "message", "success"), json(r).keys.toList()); assertNull(json(r)["message"])
        val page = data(r)
        assertEquals(listOf("content", "page", "size", "totalElements", "totalPages", "first", "last"), page.keys.toList())
        assertEquals(4, page["totalElements"]); assertEquals(4, page["totalPages"]); assertEquals(false, page["first"]); assertEquals(false, page["last"])
        val item = (page["content"] as List<*>).single() as Map<*, *>
        assertEquals(listOf("id", "userId", "userEmail", "userName", "periodMonth", "periodYear", "sectorName", "action", "resource", "details", "createdAt"), item.keys.toList())
        assertEquals(2, item["periodMonth"]); assertEquals(2031, item["periodYear"])
        assertEquals(author.name, item["userName"]); assertTrue((item["createdAt"] as String).endsWith("Z"))
    }

    @Test fun `AUDIT_LOG_VIEW exige permissao e autenticacao`() {
        val denied = call("GET", "/audit-logs", manager); status(denied, 403)
        assertEquals("ACCESS_DENIED", error(denied)["code"]); assertNull(error(denied)["details"])
        val unauthorized = call("GET", "/audit-logs", null); status(unauthorized, 401)
        assertEquals("UNAUTHORIZED", error(unauthorized)["code"])
        val allowed = call("GET", "/audit-logs"); status(allowed, 200)
    }

    @Test fun `snapshots sobrevivem exclusao setor desativacao e exclusao fisica autor`() {
        val name = "Setor Histórico Fictício ${UUID.randomUUID()}"
        val s = sector(name)
        val id = append(month = 1, year = 2030, sector = name)
        status(call("DELETE", "/sectors/$s"), 204)
        status(call("DELETE", "/users/${author.id}"), 204)
        // Exclusão física futura tampouco deve depender do snapshot de auditoria.
        jdbc.update("DELETE FROM users WHERE id = ?", author.id)
        val r = call("GET", "/audit-logs?sectorName=$name", token = manager); status(r, 403)
        val stored = jdbc.queryForMap("SELECT user_id, user_email, user_name, sector_name FROM audit_logs WHERE id = ?", id)
        assertEquals(author.id, stored["user_id"]); assertEquals(author.email, stored["user_email"])
        assertEquals(author.name, stored["user_name"]); assertEquals(name, stored["sector_name"])
    }

    @Test fun `auditoria falhando reverte escrita e rollback externo reverte trilha`() {
        val name = "Falha Fictícia ${UUID.randomUUID()}"
        jdbc.execute("""CREATE FUNCTION audit_test_reject_insert() RETURNS trigger LANGUAGE plpgsql AS ${'$'}${'$'}
            BEGIN IF NEW.details = 'Criou setor: $name' THEN RAISE EXCEPTION 'Falha fictícia' USING ERRCODE = '23514'; END IF; RETURN NEW; END; ${'$'}${'$'}""")
        jdbc.execute("CREATE TRIGGER audit_test_insert BEFORE INSERT ON audit_logs FOR EACH ROW EXECUTE FUNCTION audit_test_reject_insert()")
        try {
            val before = count()
            status(call("POST", "/sectors", body = mapOf("name" to name)), 500)
            assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM sectors WHERE name = ?", Int::class.java, name))
            assertEquals(before, count())
        } finally {
            jdbc.execute("DROP TRIGGER audit_test_insert ON audit_logs")
            jdbc.execute("DROP FUNCTION audit_test_reject_insert()")
        }
        val before = count()
        actor {
            assertFailsWith<IllegalStateException> { TransactionTemplate(transactions).executeWithoutResult {
                createSector.execute(CreateSectorInput(name))
                throw IllegalStateException("Rollback fictício")
            } }
        }
        assertEquals(before, count())
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM sectors WHERE name = ?", Int::class.java, name))
        val invalid = call("POST", "/sectors", body = mapOf("name" to "")); status(invalid, 400)
        status(call("DELETE", "/sectors/${UUID.randomUUID()}"), 404)
        assertEquals(before, count())
    }

    @Test fun `todas dezesseis acoes persistem e constraints rejeitam dados invalidos`() {
        for (action in AuditAction.entries) append(action)
        assertEquals(AuditAction.entries.map { it.name }.toSet(), content().map { it["action"] }.toSet())
        fun invalid(action: String = "LOG", month: Int? = null, year: Int? = null) = jdbc.update(
            "INSERT INTO audit_logs (id,user_id,user_email,user_name,action,resource,details,created_at,period_month,period_year) VALUES (?,?,?,?,?,'Sector','Registro fictício',now(),?,?)",
            UUID.randomUUID(), author.id, author.email, author.name, action, month, year,
        )
        assertFailsWith<DataIntegrityViolationException> { invalid(action = "INVALID") }
        assertFailsWith<DataIntegrityViolationException> { invalid(month = 13) }
        assertFailsWith<DataIntegrityViolationException> { invalid(year = 1999) }
    }

    @Test fun `registro publico exige transacao existente`() {
        actor { assertFailsWith<IllegalTransactionStateException> { register.execute(RegisterAuditEntryInput(AuditAction.LOG, "Sector", "Registro fictício")) } }
        assertEquals(0, count())
    }

    @Test fun `ultima edicao da tela vem da auditoria do setor e do lote sem setor`() {
        val name = "Unidade Fictícia ${UUID.randomUUID()}"; val id = sector(name)
        append(AuditAction.UPDATE, "NotificationTotal", "Alterou total", 3, 2030, name)
        append(AuditAction.UPDATE, "ComplianceIndicator", "Alterou meta", 3, 2030, name)
        append(AuditAction.UPSERT_BATCH, "NotificationByDescription", "Planilha", 4, 2030, null)
        append(AuditAction.UPDATE, "NotificationTotal", "Outro setor", 5, 2030, "Outra Unidade Fictícia")
        fun last(query: String): Map<String, Any?>? { val r = call("GET", "/audit-logs/last-edit?sectorId=$id&year=2030&$query", manager); status(r, 200); @Suppress("UNCHECKED_CAST") return json(r)["data"] as Map<String, Any?>? }
        assertEquals("NotificationByDescription", last("area=notifications")!!["resource"])
        assertEquals("Autor Fictício", last("area=notifications")!!["userName"])
        assertEquals("NotificationTotal", last("area=notifications&month=3")!!["resource"])
        assertEquals("ComplianceIndicator", last("area=indicators")!!["resource"])
        assertNull(last("area=indicators&month=6"))
        status(call("GET", "/audit-logs/last-edit?sectorId=$id&year=2030&area=outra", manager), 400)
    }
}
