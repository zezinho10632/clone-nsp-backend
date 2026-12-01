package com.nsp.dashboard.notifications.adapter.rest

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
class NotificationsAcceptanceTest {
    @Autowired lateinit var mvc: MockMvc
    @Autowired lateinit var mapper: ObjectMapper
    @Autowired lateinit var users: UserRepositoryPort
    @Autowired lateinit var passwords: PasswordHasherPort
    @Autowired lateinit var jdbc: JdbcTemplate
    @Autowired lateinit var lookup: OrganizationLookupPort
    @Autowired lateinit var launches: com.nsp.dashboard.notifications.usecase.query.ReadNotificationLaunchesQuery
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

    private lateinit var p: PeriodReference
    private lateinit var classification: UUID
    private lateinit var category: UUID
    private val kinds = com.nsp.dashboard.notifications.domain.NotificationKind.entries
    private val routes = listOf("totals", "classifications", "descriptions", "professional-categories", "self-notifications", "adverse-events", "growth-rates")
    private val tables = listOf("notification_totals", "notifications_by_classification", "notifications_by_description", "notifications_by_professional_category", "self_notifications", "adverse_events", "notification_growth_rates")
    private fun fixtures(months: Int = 1) {
        val id = sector()
        assertStatus(batch(listOf(id), start = 1, end = months), 200)
        p = lookup.listPeriods(id, 2030).first()
        val c = call("POST", "/classifications", body = mapOf("name" to "Classificação Fictícia")); assertStatus(c, 201)
        classification = UUID.fromString(data(c)["id"] as String)
        val pc = call("POST", "/professional-categories", body = mapOf("name" to "Categoria Fictícia")); assertStatus(pc, 201)
        category = UUID.fromString(data(pc)["id"] as String)
    }
    private fun input(route: String, period: PeriodReference = p): Map<String, Any?> {
        val coords = if(route == "growth-rates") linkedMapOf<String, Any?>("sectorId" to period.sector.id, "year" to 2030)
            else linkedMapOf<String, Any?>("periodId" to period.id, "sectorId" to period.sector.id)
        val values: Map<String, Any> = when(route) {
            "totals" -> mapOf("totalQuantity" to 42)
            "classifications" -> mapOf("classificationId" to classification, "quantity" to 4)
            "descriptions" -> mapOf("description" to "Evento Fictício", "descriptionQuantity" to 5)
            "professional-categories" -> mapOf("professionalCategoryId" to category, "quantity" to 6)
            "self-notifications" -> mapOf("notificationQuantity" to 10, "notificationPercentage" to 16.67)
            "adverse-events" -> mapOf("quantityCases" to 7, "quantityNotifications" to 2)
            else -> mapOf("growthPercentage" to -8.75)
        }
        return coords + values
    }
    private fun post(route: String, body: Any = input(route), token: String = admin) = call("POST", "/notifications/$route", token, body)
    private fun notificationBatch(route: String, inputs: List<Any>, token: String = admin) = call("POST", "/notifications/$route/batch", token, mapOf("items" to inputs))
    private fun count(table: String) = jdbc.queryForObject("SELECT count(*) FROM $table", Int::class.java)

    @Test fun `criterio descricao em branco tem mensagem e campo observados`() {
        fixtures()
        for (description in listOf("", " ", "\t\n")) {
            val r = post("descriptions", input("descriptions") + ("description" to description))
            failure(r, 400, "VALIDATION_ERROR")
            assertEquals(listOf(mapOf("field" to "description", "message" to "não deve estar em branco")), fields(r))
        }
    }
    @Test fun `criterio percentual 101 retorna VALIDATION_ERROR`() {
        fixtures(); val r = post("self-notifications", input("self-notifications") + ("notificationPercentage" to 101))
        failure(r, 400, "VALIDATION_ERROR"); assertEquals("notificationPercentage", fields(r).single()["field"])
        assertEquals("deve ser menor ou igual a 100.0", fields(r).single()["message"])
    }
    @Test fun `criterio crescimento e por setor ano sem dependencia de competencia`() {
        fixtures()
        assertStatus(call("DELETE", "/sectors/${p.sector.id}"), 204)
        val s = sector("Unidade Anual Fictícia")
        val body = mapOf("sectorId" to s, "year" to 2030, "growthPercentage" to -8.75)
        val first = post("growth-rates", body); assertStatus(first, 201)
        assertEquals(-8.75, data(first)["growthPercentage"]); assertFalse(data(first).containsKey("periodId"))
        val r = call("GET", "/notifications/growth-rates?sectorId=$s&year=2030"); assertStatus(r, 200); assertEquals(data(first), data(r))
        assertStatus(post("growth-rates", body + ("year" to 2031)), 201)
        failure(post("growth-rates", body), 409, "DUPLICATE_RESOURCE")
        assertEquals(2, count("notification_growth_rates"))
        assertStatus(call("DELETE", "/sectors/$s"), 204); assertEquals(0, count("notification_growth_rates"))
    }
    @Test fun `quantidades negativas rejeitadas antes de busca e zero aceito`() {
        fixtures()
        for (route in routes.dropLast(1)) {
            val fields = input(route).keys.filter { it.endsWith("Quantity") || it == "quantity" || it.startsWith("quantity") }
            for (field in fields) {
                val r = post(route, input(route) + mapOf(field to -1, "periodId" to UUID.randomUUID()))
                failure(r, 400, "VALIDATION_ERROR"); assertEquals(field, fields(r).single()["field"])
            }
            assertStatus(post(route, input(route) + fields.associateWith { 0 }), 201)
        }
    }
    @Test fun `ano obrigatorio e limitado e corpos incompletos BAD_REQUEST`() {
        fixtures()
        failure(post("growth-rates", input("growth-rates") - "year"), 400, "BAD_REQUEST")
        for (year in listOf(1999, 2101)) failure(post("growth-rates", input("growth-rates") + ("year" to year)), 400, "VALIDATION_ERROR")
        for (year in listOf(2000, 2100)) assertStatus(post("growth-rates", input("growth-rates") + ("year" to year)), 201)
        for (route in routes) {
            val r = post(route, emptyMap<String, Any>())
            failure(r, 400, "BAD_REQUEST"); assertNull(error(r)["details"])
        }
    }
    @Test fun `forma ordem mensagens e autor de todos os recursos`() {
        fixtures()
        val specific = listOf(listOf("totalQuantity"), listOf("classificationId", "classificationName", "classificationQuantity"), listOf("description", "descriptionQuantity"), listOf("professionalCategoryId", "professionalCategory", "professionalQuantity"), listOf("notificationQuantity", "notificationPercentage"), listOf("quantityCases", "quantityNotifications"), listOf("growthPercentage"))
        for ((i, route) in routes.withIndex()) {
            val r = post(route); assertStatus(r, 201)
            assertEquals(listOf("data", "message", "success"), json(r).keys.toList()); assertNotNull(json(r)["message"])
            val common = if (route == "growth-rates") listOf("id", "sectorId", "year") else listOf("id", "periodId", "sectorId")
            val end = if(route == "adverse-events") listOf("createdAt", "updatedAt") else listOf("createdBy", "createdAt", "updatedAt")
            assertEquals(common + specific[i] + end, data(r).keys.toList())
            if(route != "adverse-events") assertEquals(author.toString(), data(r)["createdBy"])
            assertEquals(author, jdbc.queryForObject("SELECT created_by FROM ${tables[i]}", UUID::class.java))
            if(route == "self-notifications") assertEquals(16.7, data(r)["notificationPercentage"])
            if(route == "classifications") assertEquals("Classificação Fictícia", data(r)["classificationName"])
            if(route == "professional-categories") assertEquals("Categoria Fictícia", data(r)["professionalCategory"])
        }
        assertEquals("Registrou total de notificações: 42", jdbc.queryForObject("SELECT details FROM audit_logs WHERE resource = 'NotificationTotal' AND action = 'INSERT' ORDER BY created_at DESC LIMIT 1", String::class.java))
    }
    @Test fun `individual e INSERT conflitos devolvem entidade sem sobrescrever`() {
        fixtures()
        for ((i, route) in routes.withIndex()) {
            val first = post(route); assertStatus(first, 201)
            val r = post(route); failure(r, 409, "DUPLICATE_RESOURCE")
            @Suppress("UNCHECKED_CAST") val details = error(r)["details"] as Map<String, Any?>
            assertEquals(data(first), details["conflictingResource"])
            assertEquals(1, count(tables[i]))
        }
    }
    @Test fun `batch UPSERT atomico com entidade preserva id criacao e autor`() {
        fixtures()
        for ((i, route) in routes.withIndex()) {
            val one = notificationBatch(route, listOf(input(route))); assertStatus(one, 200)
            assertEquals(listOf("total", "created", "updated", "duplicates", "items"), data(one).keys.toList())
            assertEquals(1, data(one)["created"])
            @Suppress("UNCHECKED_CAST") val item = (data(one)["items"] as List<Map<String, Any?>>).single()
            assertEquals(listOf("index", "status", "data", "message"), item.keys.toList()); assertEquals("CREATED", item["status"]); assertNull(item["message"])
            @Suppress("UNCHECKED_CAST") val entity = item["data"] as Map<String, Any?>
            val changed = input(route) + when(route) {
                "totals" -> mapOf("totalQuantity" to 99)
                "classifications", "professional-categories" -> mapOf("quantity" to 99)
                "descriptions" -> mapOf("descriptionQuantity" to 99)
                "self-notifications" -> mapOf("notificationQuantity" to 99)
                "adverse-events" -> mapOf("quantityCases" to 99)
                else -> mapOf("growthPercentage" to -9.123)
            }
            val second = notificationBatch(route, listOf(changed), manager); assertStatus(second, 200); assertEquals(1, data(second)["updated"])
            @Suppress("UNCHECKED_CAST") val after = ((data(second)["items"] as List<Map<String, Any?>>).single()["data"] as Map<String, Any?>)
            for(field in listOf("id", "createdAt", "createdBy")) assertEquals(entity[field], after[field])
            assertEquals(1, count(tables[i]))
        }
    }
    @Test fun `batch repetido ignora segunda ocorrencia e retorna entidade`() {
        fixtures()
        for((i, route) in routes.withIndex()) {
            val r = notificationBatch(route, listOf(input(route), input(route))); assertStatus(r, 200)
            assertEquals(1, data(r)["created"]); assertEquals(1, data(r)["duplicates"])
            @Suppress("UNCHECKED_CAST") val items = data(r)["items"] as List<Map<String, Any?>>
            assertEquals("DUPLICATE", items[1]["status"]); assertEquals(items[0]["data"], items[1]["data"])
            assertEquals(1, count(tables[i]))
        }
    }
    @Test fun `unicidades compostas permitem outras dimensoes e normalizam descricao`() {
        fixtures()
        val c = call("POST", "/classifications", body = mapOf("name" to "Outra Classificação Fictícia")); assertStatus(c, 201)
        val pc = call("POST", "/professional-categories", body = mapOf("name" to "Outra Categoria Fictícia")); assertStatus(pc, 201)
        for(route in listOf("classifications", "descriptions", "professional-categories")) assertStatus(post(route), 201)
        assertStatus(post("classifications", input("classifications") + ("classificationId" to data(c)["id"])), 201)
        assertStatus(post("professional-categories", input("professional-categories") + ("professionalCategoryId" to data(pc)["id"])), 201)
        assertStatus(post("descriptions", input("descriptions") + ("description" to "Outro Evento Fictício")), 201)
        failure(post("descriptions", input("descriptions") + ("description" to "  EVENTO FICTÍCIO  ")), 409, "DUPLICATE_RESOURCE")
        val r = notificationBatch("descriptions", listOf(input("descriptions") + mapOf("description" to "  EVENTO FICTÍCIO  ", "descriptionQuantity" to 99)))
        assertStatus(r, 200); assertEquals(1, data(r)["updated"]); assertEquals(2, count("notifications_by_description"))
    }
    @Test fun `referencias ausentes nao gravam e setor divergente e invalidacao`() {
        fixtures()
        for(route in routes.dropLast(1)) failure(post(route, input(route) + ("periodId" to UUID.randomUUID())), 404, "PERIOD_NOT_FOUND")
        failure(post("classifications", input("classifications") + ("classificationId" to UUID.randomUUID())), 404, "NOT_FOUND")
        failure(post("professional-categories", input("professional-categories") + ("professionalCategoryId" to UUID.randomUUID())), 404, "NOT_FOUND")
        failure(post("growth-rates", input("growth-rates") + ("sectorId" to UUID.randomUUID())), 404, "NOT_FOUND")
        val other = sector("Outra Unidade Fictícia")
        for(route in routes.dropLast(1)) failure(post(route, input(route) + ("sectorId" to other)), 400, "VALIDATION_ERROR")
        tables.forEach { assertEquals(0, count(it)) }
    }
    @Test fun `batch falha inteira ao encontrar referencia ausente e vazio e invalido`() {
        fixtures()
        for((i, route) in routes.withIndex()) {
            val missing = input(route) + ((if(route == "growth-rates") "sectorId" else "periodId") to UUID.randomUUID())
            // Parênteses explicitam a chave do mapa no ramo anual.
            val r = notificationBatch(route, listOf(input(route), missing)); failure(r, 404, if(route == "growth-rates") "NOT_FOUND" else "PERIOD_NOT_FOUND")
            assertEquals(0, count(tables[i]))
            failure(notificationBatch(route, emptyList()), 400, "VALIDATION_ERROR")
        }
    }
    @Test fun `CLOSED bloqueia criar sobrescrever patch e delete`() {
        fixtures()
        val ids = routes.dropLast(1).associateWith { val r = post(it); assertStatus(r, 201); data(r)["id"] as String }
        assertStatus(call("PATCH", "/periods/${p.id}", body = mapOf("status" to "CLOSED")), 200)
        for(route in routes.dropLast(1)) {
            failure(post(route), 409, "PERIOD_CLOSED")
            failure(notificationBatch(route, listOf(input(route))), 409, "PERIOD_CLOSED")
            failure(call("PATCH", "/notifications/$route/${ids[route]}", body = input(route) - "periodId" - "sectorId"), 409, "PERIOD_CLOSED")
        }
        for(route in listOf("classifications", "descriptions", "professional-categories")) failure(call("DELETE", "/notifications/$route/${ids[route]}"), 409, "PERIOD_CLOSED")
        assertStatus(post("growth-rates"), 201)
    }
    @Test fun `PATCH de todos os recursos persiste e conflitos de chave sao 409`() {
        fixtures()
        for((i, route) in routes.withIndex()) {
            val first = post(route); assertStatus(first, 201); val id = data(first)["id"]
            val changed: Map<String, Any> = when(route) {
                "totals" -> mapOf("totalQuantity" to 13)
                "classifications", "professional-categories" -> mapOf("quantity" to 13)
                "descriptions" -> mapOf("descriptionQuantity" to 13)
                "self-notifications" -> mapOf("notificationQuantity" to 13)
                "adverse-events" -> mapOf("quantityNotifications" to 13)
                else -> mapOf("growthPercentage" to -13.125)
            }
            val r = call("PATCH", "/notifications/$route/$id", body = changed); assertStatus(r, 200)
            assertEquals(id, data(r)["id"]); assertEquals(data(first)["createdAt"], data(r)["createdAt"])
            val expectedField = if(route == "classifications") "classificationQuantity" else if(route == "professional-categories") "professionalQuantity" else changed.keys.single()
            assertEquals(changed.values.single(), data(r)[expectedField]); assertEquals(1, count(tables[i]))
            failure(call("PATCH", "/notifications/$route/${UUID.randomUUID()}", body = changed), 404, "NOT_FOUND")
        }
        val other = post("descriptions", input("descriptions") + ("description" to "Outro Evento")); assertStatus(other, 201)
        failure(call("PATCH", "/notifications/descriptions/${data(other)["id"]}", body = mapOf("description" to "EVENTO FICTÍCIO")), 409, "DUPLICATE_RESOURCE")
        failure(call("PATCH", "/notifications/descriptions/${data(other)["id"]}", body = mapOf("description" to "  ")), 400, "VALIDATION_ERROR")
    }
    @Test fun `DELETE usados pelo app apagam item e preservam outros`() {
        fixtures()
        for(route in listOf("classifications", "descriptions", "professional-categories")) {
            val r = post(route); assertStatus(r, 201)
            assertStatus(call("DELETE", "/notifications/$route/${data(r)["id"]}"), 204)
            failure(call("DELETE", "/notifications/$route/${data(r)["id"]}"), 404, "NOT_FOUND")
        }
        assertEquals(0, count("notifications_by_classification")); assertEquals(0, count("notifications_by_description")); assertEquals(0, count("notifications_by_professional_category"))
    }
    @Test fun `GET totais e eventos por doze meses sem inventar valores`() {
        fixtures(months = 2)
        val total = post("totals"); assertStatus(total, 201)
        val one = call("GET", "/notifications/totals/${data(total)["id"]}"); assertStatus(one, 200); assertEquals(data(total), data(one)); assertNull(json(one)["message"])
        val adverse = post("adverse-events"); assertStatus(adverse, 201)
        val report = call("GET", "/notifications/adverse-events?sectorId=${p.sector.id}&year=2030"); assertStatus(report, 200)
        assertEquals(listOf("sectorId", "sectorName", "year", "data"), data(report).keys.toList())
        @Suppress("UNCHECKED_CAST") val months = data(report)["data"] as Map<String, Map<String, Any?>>
        assertEquals((1..12).map(Int::toString), months.keys.toList()); assertEquals(data(adverse), months["1"]!!["adverseEvent"]); assertNull(months["2"]!!["adverseEvent"])
        assertEquals(1, launches.byPeriod(kinds[0], p.id).size)
        assertEquals(1, launches.bySectorAndYear(kinds[5], p.sector.id, 2030).size)
        val semTaxa = call("GET", "/notifications/growth-rates?sectorId=${p.sector.id}&year=2030"); assertStatus(semTaxa, 200); assertNull(json(semTaxa)["data"])
        failure(call("GET", "/notifications/growth-rates?sectorId=${UUID.randomUUID()}&year=2030"), 404, "NOT_FOUND")
    }
    @Test fun `permissoes seguem validacao 400 depois 403 depois busca 404`() {
        fixtures()
        val permissions = routes.zip(listOf("NOTIFICATION_TOTAL", "NOTIFICATION_BY_CLASSIFICATION", "NOTIFICATION_BY_DESCRIPTION", "NOTIFICATION_BY_PROFESSIONAL_CATEGORY", "SELF_NOTIFICATION", "ADVERSE_EVENT", "NOTIFICATION_GROWTH_RATE"))
        val previousPermissions = jdbc.queryForList("SELECT permission_id FROM role_permissions WHERE role = 'MANAGER'", UUID::class.java)
        try {
        for((route, permission) in permissions) {
            jdbc.update("DELETE FROM role_permissions WHERE role = 'MANAGER' AND permission_id IN (SELECT id FROM permissions WHERE name LIKE ?)", "${permission}_%")
            // Permissões são recarregadas a cada requisição pela identidade.
            failure(post(route, token = manager), 403, "ACCESS_DENIED")
            failure(notificationBatch(route, listOf(input(route)), manager), 403, "ACCESS_DENIED")
            failure(call("PATCH", "/notifications/$route/${UUID.randomUUID()}", manager, input(route) - "periodId" - "sectorId" - "year"), 403, "ACCESS_DENIED")
            val invalid = input(route) + ((if(route == "growth-rates") "year" else if(route == "descriptions") "descriptionQuantity" else if(route == "self-notifications") "notificationQuantity" else if(route == "adverse-events") "quantityCases" else if(route == "totals") "totalQuantity" else "quantity") to -1)
            failure(post(route, invalid, manager), 400, "VALIDATION_ERROR")
        }
        for(route in listOf("classifications", "descriptions", "professional-categories")) failure(call("DELETE", "/notifications/$route/${UUID.randomUUID()}", manager), 403, "ACCESS_DENIED")
        } finally {
            jdbc.update("DELETE FROM role_permissions WHERE role = 'MANAGER'")
            previousPermissions.forEach { jdbc.update("INSERT INTO role_permissions (role, permission_id) VALUES ('MANAGER', ?)", it) }
        }
    }
    @Test fun `periodo e setor removidos cascateiam no banco e FK composta protege`() {
        fixtures()
        for(route in routes) assertStatus(post(route), 201)
        val other = sector("Setor Divergente Fictício")
        for(table in tables.dropLast(1)) assertFailsWith<org.springframework.dao.DataIntegrityViolationException> { jdbc.update("UPDATE $table SET sector_id = ?", other) }
        jdbc.update("DELETE FROM periods WHERE id = ?", p.id)
        tables.dropLast(1).forEach { assertEquals(0, count(it)) }; assertEquals(1, count(tables.last()))
        assertStatus(call("DELETE", "/sectors/${p.sector.id}"), 204); tables.forEach { assertEquals(0, count(it)) }
    }
    @Test fun `banco exige UNIQUE CHECK e referencias validas`() {
        fixtures()
        for((i, route) in routes.withIndex()) {
            assertStatus(post(route), 201)
            val coordinates = if(route == "growth-rates") "sector_id, year" else "period_id, sector_id"
            val fields = when(route) {
                "totals" -> "total_quantity"
                "classifications" -> "classification_id, quantity"
                "descriptions" -> "description, description_quantity"
                "professional-categories" -> "professional_category_id, quantity"
                "self-notifications" -> "notification_quantity, notification_percentage"
                "adverse-events" -> "quantity_cases, quantity_notifications"
                else -> "growth_percentage"
            }
            assertFailsWith<org.springframework.dao.DataIntegrityViolationException> {
                jdbc.update("INSERT INTO ${tables[i]} (id, $coordinates, $fields, created_at, updated_at) SELECT ?, $coordinates, $fields, created_at, updated_at FROM ${tables[i]}", UUID.randomUUID())
            }
            val bad = if(route == "growth-rates") "year = 0" else if(route == "descriptions") "description = ''" else if(route == "self-notifications") "notification_percentage = 101" else fields.substringAfterLast(", ") + " = -1"
            assertFailsWith<org.springframework.dao.DataIntegrityViolationException> { jdbc.update("UPDATE ${tables[i]} SET $bad") }
        }
        assertFailsWith<org.springframework.dao.DataIntegrityViolationException> { jdbc.update("UPDATE notifications_by_classification SET classification_id = ?", UUID.randomUUID()) }
        assertFailsWith<org.springframework.dao.DataIntegrityViolationException> { jdbc.update("UPDATE notifications_by_professional_category SET professional_category_id = ?", UUID.randomUUID()) }
    }
    @Test fun `falha na auditoria reverte lote inclusive sobrescrita`() {
        fixtures(months = 2)
        val second = lookup.listPeriods(p.sector.id, 2030)[1]
        assertStatus(post("totals"), 201)
        val before = launches.byPeriod(kinds[0], p.id)
        jdbc.execute("""
            CREATE FUNCTION reject_fictitious_notification_audit() RETURNS trigger LANGUAGE plpgsql AS ${'$'}${'$'}
            BEGIN
                IF NEW.resource = 'NotificationTotal' AND NEW.action = 'UPSERT_BATCH' THEN RAISE EXCEPTION 'Falha fictícia'; END IF;
                RETURN NEW;
            END ${'$'}${'$'}
        """)
        jdbc.execute("CREATE TRIGGER reject_fictitious_notification_audit BEFORE INSERT ON audit_logs FOR EACH ROW EXECUTE FUNCTION reject_fictitious_notification_audit()")
        try {
            failure(notificationBatch("totals", listOf(input("totals") + ("totalQuantity" to 99), input("totals", second))), 500, "INTERNAL_ERROR")
            assertEquals(before, launches.byPeriod(kinds[0], p.id)); assertTrue(launches.byPeriod(kinds[0], second.id).isEmpty()); assertEquals(1, count("notification_totals"))
        } finally {
            jdbc.execute("DROP TRIGGER reject_fictitious_notification_audit ON audit_logs")
            jdbc.execute("DROP FUNCTION reject_fictitious_notification_audit()")
        }
    }
    @Test fun `POST concorrente cria uma linha e lotes concorrentes preservam a chave`() {
        fixtures()
        val pool = Executors.newFixedThreadPool(2)
        try {
            for((i, route) in routes.withIndex()) {
                val gate = java.util.concurrent.CyclicBarrier(2)
                val inputs = List(2) { Callable { gate.await(10, TimeUnit.SECONDS); post(route) } }
                val results = pool.invokeAll(inputs, 20, TimeUnit.SECONDS).map { it.get(1, TimeUnit.SECONDS) }
                assertEquals(listOf(201, 409), results.map { it.response.status }.sorted())
                assertEquals(1, count(tables[i]))
                val batches = pool.invokeAll(List(2) { Callable { notificationBatch(route, listOf(input(route))) } }, 20, TimeUnit.SECONDS).map { it.get(1, TimeUnit.SECONDS) }
                batches.forEach { assertStatus(it, 200); assertEquals(1, data(it)["updated"]) }
                assertEquals(1, count(tables[i]))
            }
        } finally { pool.shutdownNow() }
    }
}
