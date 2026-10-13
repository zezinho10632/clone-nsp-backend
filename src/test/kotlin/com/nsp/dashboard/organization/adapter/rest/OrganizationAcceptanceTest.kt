package com.nsp.dashboard.organization.adapter.rest

import com.nsp.dashboard.TestcontainersConfiguration
import com.nsp.dashboard.identity.domain.*
import com.nsp.dashboard.identity.usecase.port.*
import com.nsp.dashboard.organization.domain.*
import com.nsp.dashboard.organization.usecase.port.*
import com.nsp.dashboard.organization.domain.policy.PeriodLaunchPolicy
import com.nsp.dashboard.shared.domain.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request
import tools.jackson.databind.ObjectMapper
import java.time.Instant
import java.util.UUID
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.*

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class OrganizationAcceptanceTest {
    @Autowired lateinit var mvc: MockMvc
    @Autowired lateinit var mapper: ObjectMapper
    @Autowired lateinit var users: UserRepositoryPort
    @Autowired lateinit var passwords: PasswordHasherPort
    @Autowired lateinit var jdbc: JdbcTemplate
    @Autowired lateinit var lookup: OrganizationLookupPort
    private lateinit var admin: String
    private lateinit var manager: String
    private lateinit var author: UUID
    private val entityFields = listOf("id", "name", "active", "createdAt", "updatedAt")
    private val pageFields = listOf("content", "page", "size", "totalElements", "totalPages", "first", "last")
    private val periodFields = listOf("id", "sectorId", "month", "year", "active", "status", "createdAt", "updatedAt", "sectorName")

    @BeforeEach fun setup() {
        jdbc.update("DELETE FROM periods")
        jdbc.update("DELETE FROM sectors")
        jdbc.update("DELETE FROM classifications")
        jdbc.update("DELETE FROM professional_categories")
        val now = Instant.now()
        val password = "senha-ficticia-123"
        fun account(role: Role): Pair<UUID, String> {
            val u = users.save(User.create("Usuário Fictício", "${UUID.randomUUID()}@exemplo.test", passwords.hash(password), role, null, now))
            val login = call("POST", "/auth/login", token = null, body = mapOf("email" to u.email, "password" to password))
            assertStatus(login, 200)
            return u.id to (data(login)["token"] as String)
        }
        val a = account(Role.ADMIN)
        author = a.first; admin = a.second
        manager = account(Role.MANAGER).second
    }
    private fun call(method: String, path: String, token: String? = admin, body: Any? = null): MvcResult {
        val builder = request(HttpMethod.valueOf(method), "/api/v1$path").contextPath("/api/v1")
        token?.let { builder.header("Authorization", "Bearer $it") }
        body?.let { builder.contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(it)) }
        return mvc.perform(builder).andReturn()
    }
    @Suppress("UNCHECKED_CAST")
    private fun json(r: MvcResult): Map<String, Any?> = mapper.readValue(r.response.contentAsString, Map::class.java) as Map<String, Any?>
    @Suppress("UNCHECKED_CAST")
    private fun data(r: MvcResult): Map<String, Any?> = json(r)["data"] as Map<String, Any?>
    @Suppress("UNCHECKED_CAST")
    private fun error(r: MvcResult): Map<String, Any?> = json(r)["error"] as Map<String, Any?>
    private fun assertStatus(r: MvcResult, expected: Int) = assertEquals(expected, r.response.status, r.response.contentAsString)
    private fun failure(r: MvcResult, status: Int, code: String) { assertStatus(r, status); assertEquals(code, error(r)["code"]) }
    private fun sector(name: String = "Unidade Fictícia"): UUID {
        val r = call("POST", "/sectors", body = mapOf("name" to name))
        assertStatus(r, 201)
        return UUID.fromString(data(r)["id"] as String)
    }
    private fun batch(ids: List<UUID>, years: List<Int> = listOf(2030), start: Int = 1, end: Int = 12, token: String = admin) =
        call("POST", "/periods", token, mapOf("years" to years, "sectorIds" to ids, "startMonth" to start, "endMonth" to end))
    @Suppress("UNCHECKED_CAST")
    private fun fields(r: MvcResult): List<Map<String, Any?>> = (error(r)["details"] as Map<String, Any?>)["fields"] as List<Map<String, Any?>>

    @Test fun `criterio setor duplicado retorna 409 com mensagem observada`() {
        sector("Setor Fictício")
        val result = call("POST", "/sectors", body = mapOf("name" to "Setor Fictício"))
        failure(result, 409, "SECTOR_ALREADY_EXISTS")
        assertEquals("Setor com nome Setor Fictício já existe", error(result)["message"])
        assertNull(error(result)["details"])
        failure(call("POST", "/sectors", body = mapOf("name" to "  SETOR FICTÍCIO  ")), 409, "SECTOR_ALREADY_EXISTS")
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM sectors", Int::class.java))
    }
    @Test fun `criterio nomes com zero e 121 caracteres tem mensagem exata`() {
        for (name in listOf("", "a".repeat(121), "   ")) {
            val result = call("POST", "/sectors", body = mapOf("name" to name))
            failure(result, 400, "VALIDATION_ERROR")
            assertEquals(listOf(mapOf("field" to "name", "message" to "nome deve ter entre 1 e 120 caracteres")), fields(result))
        }
        assertStatus(call("POST", "/sectors", body = mapOf("name" to "a".repeat(120))), 201)
    }
    @Test fun `criterio lote existente e idempotente com doze ignorados`() {
        val id = sector()
        val first = batch(listOf(id))
        assertStatus(first, 200); assertEquals(12, data(first)["created"])
        val periodId = lookup.listPeriods(id, 2030).first().id
        assertStatus(call("PATCH", "/periods/$periodId", body = mapOf("status" to "CLOSED")), 200)
        val before = data(call("GET", "/periods/$periodId"))
        val repeated = batch(listOf(id))
        assertStatus(repeated, 200)
        assertEquals(before, data(call("GET", "/periods/$periodId")))
        assertEquals(listOf("created", "ignored", "failed", "years", "sectors", "createdIds"), data(repeated).keys.toList())
        assertEquals(0, data(repeated)["created"]); assertEquals(12, data(repeated)["ignored"])
        assertEquals(emptyList<Any>(), data(repeated)["failed"]); assertEquals(emptyList<Any>(), data(repeated)["createdIds"])
        assertEquals("Períodos criados com sucesso", json(repeated)["message"])
        assertEquals(12, jdbc.queryForObject("SELECT count(*) FROM periods", Int::class.java))
    }
    @Test fun `criterio seis anos rejeitados com mensagem generica e detalhe observado`() {
        val result = batch(listOf(sector()), (2030..2035).toList())
        failure(result, 400, "VALIDATION_ERROR")
        assertEquals("Erro de validação", error(result)["message"])
        assertEquals(listOf(mapOf("field" to "years", "message" to "Informe entre 1 e 5 anos")), fields(result))
    }
    @Test fun `criterio periods reproduz pagina e agregacao por setor somente da pagina`() {
        val id = sector(); batch(listOf(id), listOf(2030, 2029))
        val result = call("GET", "/periods?size=5")
        assertStatus(result, 200)
        val d = data(result)
        assertEquals(listOf("mode", "periods", "years", "sectors", "page", "size", "totalElements", "totalPages", "first", "last"), d.keys.toList())
        assertEquals("GROUPED_BY_SECTOR", d["mode"])
        assertEquals(emptyList<Any>(), d["periods"]); assertEquals(emptyList<Any>(), d["years"])
        assertEquals(24, d["totalElements"]); assertEquals(5, d["totalPages"])
        val s = (d["sectors"] as List<*>).single() as Map<*, *>
        assertEquals(listOf("sectorId", "sectorName", "years"), s.keys.toList())
        assertEquals(id.toString(), s["sectorId"])
        val y = (s["years"] as List<*>).single() as Map<*, *>
        assertEquals(listOf("year", "periods"), y.keys.toList())
        val p = y["periods"] as List<*>
        assertEquals(5, p.size)
        assertEquals(periodFields, (p.first() as Map<*, *>).keys.toList())
        assertNull((p.first() as Map<*, *>)["sectorName"])
        assertNull(json(result)["message"])
    }
    @Test fun `setor UUID v4 persiste autor renomear preserva id timestamps e nome unico`() {
        val id = sector()
        assertEquals(4, id.version())
        val first = data(call("GET", "/sectors/$id"))
        assertEquals(entityFields + "createdBy", first.keys.toList())
        assertEquals(author.toString(), first["createdBy"])
        val updated = call("PATCH", "/sectors/$id", body = mapOf("name" to "Nome Atualizado"))
        assertStatus(updated, 200)
        assertEquals(id.toString(), data(updated)["id"])
        assertEquals(first["createdAt"], data(updated)["createdAt"])
        assertNotEquals(first["updatedAt"], data(updated)["updatedAt"])
        assertEquals("Nome Atualizado", lookup.resolveSector(id).name)
        assertEquals(id, lookup.resolveSector("  NOME ATUALIZADO ").id)
        sector("Outro Fictício")
        failure(call("PATCH", "/sectors/$id", body = mapOf("name" to "outro fictício")), 409, "SECTOR_ALREADY_EXISTS")
        // Renomeação libera o nome anterior para um novo setor.
        assertNotEquals(id, sector("Unidade Fictícia"))
        assertEquals("Nome Atualizado", lookup.resolveSector(id).name)
    }
    @Test fun `DELETE setor e hard cascateia periodos e nao afeta outro setor`() {
        val first = sector(); val other = sector("Outra Unidade Fictícia")
        val result = batch(listOf(first, other), start = 1, end = 2)
        assertStatus(result, 200)
        val firstPeriods = lookup.listPeriods(first, 2030)
        val deleted = call("DELETE", "/sectors/$first")
        assertStatus(deleted, 204); assertEquals("", deleted.response.contentAsString)
        failure(call("GET", "/sectors/$first"), 404, "NOT_FOUND")
        for (p in firstPeriods) failure(call("GET", "/periods/${p.id}"), 404, "PERIOD_NOT_FOUND")
        assertEquals(2, lookup.listPeriods(other, 2030).size)
        assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM periods", Int::class.java))
    }
    @Test fun `MANAGER cria setor fecha reabre mas nao exclui setor inclusive ausente`() {
        val created = call("POST", "/sectors", manager, mapOf("name" to "Unidade Fictícia"))
        assertStatus(created, 201)
        val id = UUID.fromString(data(created)["id"] as String)
        val b = batch(listOf(id), start = 1, end = 1, token = manager)
        assertStatus(b, 200)
        val p = lookup.listPeriods(id, 2030).single()
        for (status in listOf("CLOSED", "OPEN")) {
            val r = call("PATCH", "/periods/${p.id}", manager, mapOf("status" to status))
            assertStatus(r, 200); assertEquals(status, data(r)["status"])
            assertEquals(status, lookup.resolvePeriod(p.id).status.name)
        }
        for (sectorId in listOf(id, UUID.randomUUID())) {
            val r = call("DELETE", "/sectors/$sectorId", manager)
            failure(r, 403, "ACCESS_DENIED"); assertNull(error(r)["details"])
        }
    }
    @Test fun `PATCH periodo valida status antes de busca rejeita VALIDATED e campos extras`() {
        val missing = UUID.randomUUID()
        for (status in listOf("VALIDATED", "INVALIDO", "")) {
            val result = call("PATCH", "/periods/$missing", manager, mapOf("status" to status))
            failure(result, 400, "VALIDATION_ERROR")
            assertEquals(listOf(mapOf("field" to "status", "message" to "Status deve ser OPEN ou CLOSED")), fields(result))
        }
        for (body in listOf(emptyMap<String, Any>(), mapOf("active" to false), mapOf("status" to "OPEN", "active" to false))) {
            val result = call("PATCH", "/periods/$missing", manager, body)
            failure(result, 400, "BAD_REQUEST"); assertNull(error(result)["details"])
        }
        failure(call("PATCH", "/periods/$missing", manager, mapOf("status" to "CLOSED")), 404, "PERIOD_NOT_FOUND")
        failure(call("GET", "/periods/$missing", manager), 404, "PERIOD_NOT_FOUND")
        failure(call("DELETE", "/periods/$missing"), 405, "METHOD_NOT_ALLOWED")
    }
    @Test fun `validacao corpo antes de permissao e permissao antes de busca`() {
        val permission = jdbc.queryForObject("SELECT id FROM permissions WHERE name = 'SECTOR_UPDATE'", UUID::class.java)!!
        jdbc.update("DELETE FROM role_permissions WHERE role = 'MANAGER' AND permission_id = ?", permission)
        try {
            val missing = UUID.randomUUID()
            failure(call("PATCH", "/sectors/$missing", manager, mapOf("name" to "")), 400, "VALIDATION_ERROR")
            val result = call("PATCH", "/sectors/$missing", manager, mapOf("name" to "Nome Válido"))
            failure(result, 403, "ACCESS_DENIED"); assertNull(error(result)["details"])
        } finally {
            jdbc.update("INSERT INTO role_permissions (role, permission_id) VALUES ('MANAGER', ?)", permission)
        }
    }
    @Test fun `lote valida todos anos meses setores e nao grava parcialmente`() {
        val s = sector()
        for (years in listOf(emptyList(), listOf(1999), listOf(2030, 2101))) failure(batch(listOf(s), years), 400, "VALIDATION_ERROR")
        for ((start, end) in listOf(0 to 12, 1 to 13, 6 to 5)) failure(batch(listOf(s), start = start, end = end), 400, "VALIDATION_ERROR")
        failure(batch(emptyList()), 400, "VALIDATION_ERROR")
        failure(batch(listOf(s, UUID.randomUUID())), 404, "NOT_FOUND")
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM periods", Int::class.java))
        failure(call("POST", "/periods", body = mapOf("years" to listOf(2030))), 400, "BAD_REQUEST")
        failure(call("POST", "/sectors", body = emptyMap<String, Any>()), 400, "BAD_REQUEST")
    }
    @Test fun `lote concorrente nao duplica e conta existentes como ignorados`() {
        val s = sector()
        val executor = Executors.newFixedThreadPool(2)
        try {
            val results = executor.invokeAll(List(2) { Callable { batch(listOf(s)) } }).map { it.get(30, TimeUnit.SECONDS) }
            results.forEach { assertStatus(it, 200) }
            assertEquals(12, results.sumOf { data(it)["created"] as Int })
            assertEquals(12, results.sumOf { data(it)["ignored"] as Int })
            assertEquals(12, jdbc.queryForObject("SELECT count(*) FROM periods", Int::class.java))
        } finally { executor.shutdownNow() }
    }
    @Test fun `periodos consultados por setor ano expostos como snapshots com politica`() {
        val first = sector(); val second = sector("Segunda Unidade Fictícia")
        batch(listOf(first, second), listOf(2029, 2030), 2, 3)
        val listed = lookup.listPeriods(first, 2030)
        assertEquals(listOf(2, 3), listed.map { it.month })
        assertEquals(setOf(first, second), lookup.listSectors().map { it.id }.toSet())
        val p = lookup.resolvePeriod(listed.first().id)
        assertEquals(first, p.sector.id); assertEquals(PeriodStatus.OPEN, p.status)
        PeriodLaunchPolicy.requireOpen(p.status)
        call("PATCH", "/periods/${p.id}", body = mapOf("status" to "CLOSED"))
        assertFailsWith<ConflictException> { PeriodLaunchPolicy.requireOpen(lookup.resolvePeriod(p.id).status) }
        val filtered = data(call("GET", "/periods?sectorIds=$first&year=2030&size=200"))
        assertEquals(2, filtered["totalElements"])
        val individual = data(call("GET", "/periods/${p.id}"))
        assertEquals(periodFields, individual.keys.toList()); assertEquals("Unidade Fictícia", individual["sectorName"])
    }
    @Test fun `cadastros classificacao categoria CRUD paginacao soft delete e lookup`() {
        for (path in listOf("classifications", "professional-categories")) {
            val result = call("POST", "/$path", manager, mapOf("name" to "Nome Fictício"))
            assertStatus(result, 201)
            val d = data(result); assertEquals(entityFields, d.keys.toList())
            val id = UUID.fromString(d["id"] as String)
            val page = data(call("GET", "/$path?size=100", manager))
            assertEquals(pageFields, page.keys.toList()); assertEquals(1, page["totalElements"])
            failure(call("POST", "/$path", manager, mapOf("name" to "nome fictício")), 409, "DUPLICATE_RESOURCE")
            val update = call("PATCH", "/$path/$id", manager, mapOf("name" to "Nome Alterado"))
            assertStatus(update, 200); assertEquals(d["createdAt"], data(update)["createdAt"])
            assertStatus(call("DELETE", "/$path/$id", manager), 204)
            val stored = data(call("GET", "/$path/$id", manager))
            assertEquals(false, stored["active"]); assertEquals("Nome Alterado", stored["name"])
            if (path == "classifications") assertFalse(lookup.resolveClassification(id).active)
            else assertFalse(lookup.resolveProfessionalCategory(id).active)
            failure(call("GET", "/$path/${UUID.randomUUID()}"), 404, "NOT_FOUND")
            failure(call("PATCH", "/$path/$id", body = mapOf("name" to "")), 400, "VALIDATION_ERROR")
        }
    }
    @Test fun `constraints banco protegem FK unicidade nome competencia mes ano e status`() {
        val s = sector(); batch(listOf(s), start = 1, end = 1)
        fun insertPeriod(sector: UUID = s, month: Int = 1, year: Int = 2030, status: String = "OPEN") =
            jdbc.update("INSERT INTO periods (id, sector_id, month, year, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, now(), now())", UUID.randomUUID(), sector, month, year, status)
        assertFailsWith<org.springframework.dao.DataIntegrityViolationException> { insertPeriod() }
        assertFailsWith<org.springframework.dao.DataIntegrityViolationException> { insertPeriod(sector = UUID.randomUUID()) }
        assertFailsWith<org.springframework.dao.DataIntegrityViolationException> { insertPeriod(month = 13) }
        assertFailsWith<org.springframework.dao.DataIntegrityViolationException> { insertPeriod(year = 1999) }
        assertFailsWith<org.springframework.dao.DataIntegrityViolationException> { insertPeriod(month = 2, status = "VALIDATED") }
        assertFailsWith<org.springframework.dao.DataIntegrityViolationException> {
            jdbc.update("INSERT INTO sectors (id, name, created_at, updated_at) VALUES (?, ?, now(), now())", UUID.randomUUID(), "  UNIDADE FICTÍCIA  ")
        }
    }
    @Test fun `leituras exigem autenticacao paginas setor e erro sem corpo`() {
        val s = sector()
        for (path in listOf("/sectors", "/sectors/$s", "/periods", "/classifications", "/professional-categories")) failure(call("GET", path, token = null), 401, "UNAUTHORIZED")
        val page = data(call("GET", "/sectors?size=100", manager))
        assertEquals(pageFields, page.keys.toList()); assertEquals(1, page["totalElements"])
        failure(call("POST", "/sectors", manager), 400, "BAD_REQUEST")
    }
    @Test fun `permissoes do catalogo protegem todas as rotas organization`() {
        val prefixes = mapOf("sectors" to "SECTOR", "classifications" to "CLASSIFICATION", "professional-categories" to "PROFESSIONAL_CATEGORY")
        val names = prefixes.values.flatMap { listOf("${it}_VIEW", "${it}_CREATE", "${it}_UPDATE", "${it}_DELETE") } + listOf("PERIOD_VIEW", "PERIOD_BATCH", "PERIOD_PATCH")
        val removed = jdbc.queryForList("SELECT permission_id FROM role_permissions WHERE role = 'MANAGER' AND permission_id IN (SELECT id FROM permissions WHERE name IN (${names.joinToString { "'${it}'" }}))", UUID::class.java)
        jdbc.update("DELETE FROM role_permissions WHERE role = 'MANAGER' AND permission_id IN (SELECT id FROM permissions WHERE name IN (${names.joinToString { "'${it}'" }}))")
        try {
            val missing = UUID.randomUUID()
            for (path in prefixes.keys) {
                failure(call("GET", "/$path", manager), 403, "ACCESS_DENIED")
                failure(call("GET", "/$path/$missing", manager), 403, "ACCESS_DENIED")
                failure(call("POST", "/$path", manager, mapOf("name" to "Nome Fictício")), 403, "ACCESS_DENIED")
                failure(call("PATCH", "/$path/$missing", manager, mapOf("name" to "Nome Fictício")), 403, "ACCESS_DENIED")
                failure(call("DELETE", "/$path/$missing", manager), 403, "ACCESS_DENIED")
            }
            failure(call("GET", "/periods", manager), 403, "ACCESS_DENIED")
            failure(call("GET", "/periods/$missing", manager), 403, "ACCESS_DENIED")
            failure(batch(listOf(missing), token = manager), 403, "ACCESS_DENIED")
            failure(call("PATCH", "/periods/$missing", manager, mapOf("status" to "OPEN")), 403, "ACCESS_DENIED")
            failure(call("PATCH", "/periods/$missing", manager, mapOf("status" to "VALIDATED")), 400, "VALIDATION_ERROR")
        } finally {
            removed.forEach { jdbc.update("INSERT INTO role_permissions (role, permission_id) VALUES ('MANAGER', ?)", it) }
        }
    }
    @Test fun `criacoes concorrentes de setor retornam conflito sem sobrescrever`() {
        val executor = Executors.newFixedThreadPool(2)
        try {
            val results = executor.invokeAll(List(2) { Callable { call("POST", "/sectors", body = mapOf("name" to "Concorrente Fictício")) } }).map { it.get(30, TimeUnit.SECONDS) }
            assertEquals(listOf(201, 409), results.map { it.response.status }.sorted())
            assertEquals("SECTOR_ALREADY_EXISTS", error(results.single { it.response.status == 409 })["code"])
            assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM sectors", Int::class.java))
        } finally { executor.shutdownNow() }
    }

    @Test fun `filtro sectorId observado retorna modo FLAT com periodos e paginacao`() {
        val s = sector(); val other = sector("Outra Unidade Fictícia")
        batch(listOf(s, other), listOf(2029, 2030), 1, 2)
        val d = data(call("GET", "/periods?sectorId=$s&year=2030&size=100"))
        assertEquals("FLAT", d["mode"])
        assertEquals(emptyList<Any>(), d["sectors"]); assertEquals(emptyList<Any>(), d["years"])
        assertEquals(2, d["totalElements"])
        val p = (d["periods"] as List<*>).map { it as Map<*, *> }
        assertEquals(listOf(2, 1), p.map { it["month"] })
        assertTrue(p.all { it["sectorId"] == s.toString() })
        assertEquals(periodFields, p.first().keys.toList())
        assertEquals(4, data(call("GET", "/periods?sectorIds=$s&size=100"))["totalElements"])
    }

}
