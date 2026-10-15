package com.nsp.dashboard.indicators.adapter.rest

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
class IndicatorsAcceptanceTest {
    @Autowired lateinit var mvc: MockMvc
    @Autowired lateinit var mapper: ObjectMapper
    @Autowired lateinit var users: UserRepositoryPort
    @Autowired lateinit var passwords: PasswordHasherPort
    @Autowired lateinit var jdbc: JdbcTemplate
    @Autowired lateinit var lookup: OrganizationLookupPort
    @Autowired lateinit var launches: com.nsp.dashboard.indicators.usecase.query.ReadIndicatorLaunchesQuery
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

    private val fieldNames = linkedMapOf(
        "compliance" to listOf("completeWristband", "patientCommunication", "medicationIdentified", "handHygieneAdherence", "fallRiskAssessment", "pressureInjuryRiskAssessment"),
        "fall-risk" to listOf("assessedOnAdmission", "highRisk", "mediumRisk", "lowRisk"),
        "pressure-injury" to listOf("assessedOnAdmission", "veryHigh", "highRisk", "mediumRisk", "lowRisk", "moderateRisk", "notAssessed"),
    )
    private val tables = listOf("compliance_indicators", "fall_risk_assessments", "pressure_injury_risk_assessments")
    private val kinds = com.nsp.dashboard.indicators.domain.IndicatorKind.entries
    private fun periods(count: Int = 1): List<PeriodReference> {
        val s = sector(); assertStatus(batch(listOf(s), start = 1, end = count), 200)
        return lookup.listPeriods(s, 2030)
    }
    private fun input(type: String, p: PeriodReference, value: Double = 12.3456789): Map<String, Any?> =
        linkedMapOf<String, Any?>("periodId" to p.id, "sectorId" to p.sector.id) + fieldNames.getValue(type).associateWith { value }
    private fun post(type: String, body: Any) = call("POST", "/indicators/$type", body = body)
    private fun indicatorBatch(type: String, inputs: List<Any>) = call("POST", "/indicators/$type/batch", body = mapOf("items" to inputs))
    private fun count(table: String) = jdbc.queryForObject("SELECT count(*) FROM $table", Int::class.java)

    @Test fun `criterio 101 em todos os seis campos de compliance`() {
        val p = periods().single()
        for (field in fieldNames.getValue("compliance")) {
            val result = post("compliance", input("compliance", p) + (field to 101))
            failure(result, 400, "VALIDATION_ERROR")
            assertEquals(listOf(mapOf("field" to field, "message" to "deve ser menor ou igual a 100")), fields(result))
        }
        assertEquals(0, count(tables[0]))
    }
    @Test fun `criterio todos os percentuais de queda e LP rejeitam negativo e 101`() {
        val p = periods().single()
        for (type in listOf("fall-risk", "pressure-injury")) for (field in fieldNames.getValue(type)) for (value in listOf(-0.1, 100.1)) {
            val result = post(type, input(type, p) + (field to value))
            failure(result, 400, "VALIDATION_ERROR")
            assertEquals(field, fields(result).single()["field"])
            assertEquals(if (value < 0) "deve ser maior ou igual a 0" else "deve ser menor ou igual a 100", fields(result).single()["message"])
        }
    }
    @Test fun `criterio periodo ausente retorna PERIOD_NOT_FOUND`() {
        val p = periods().single()
        for (type in fieldNames.keys) failure(post(type, input(type, p) + ("periodId" to UUID.randomUUID())), 404, "PERIOD_NOT_FOUND")
        tables.forEach { assertEquals(0, count(it)) }
    }
    @Test fun `criterio individual repetido tem entidade atual em conflictingResource`() {
        val p = periods().single()
        for (type in fieldNames.keys) {
            val first = post(type, input(type, p)); assertStatus(first, 201)
            val duplicate = post(type, input(type, p, 99.9))
            failure(duplicate, 409, "DUPLICATE_RESOURCE")
            assertEquals(data(first), (error(duplicate)["details"] as Map<*, *>)["conflictingResource"])
        }
        tables.forEach { assertEquals(1, count(it)) }
    }
    @Test fun `criterio repetir lote sobrescreve e audita texto real`() {
        val p = periods().single()
        for ((i, type) in fieldNames.keys.withIndex()) {
            val first = indicatorBatch(type, listOf(input(type, p))); assertStatus(first, 200)
            val original = launches.byPeriod(kinds[i], p.id)!!
            val repeated = indicatorBatch(type, listOf(input(type, p, 23.456789)))
            assertStatus(repeated, 200); assertEquals(1, data(repeated)["updated"]); assertEquals(0, data(repeated)["created"])
            val updated = launches.byPeriod(kinds[i], p.id)!!
            assertEquals(original.id, updated.id); assertEquals(original.createdAt, updated.createdAt); assertEquals(original.createdBy, updated.createdBy)
            assertTrue(updated.values.filterKeys { it in fieldNames.getValue(type) }.values.all { it == 23.456789 })
            val audit = jdbc.queryForMap("SELECT * FROM audit_logs WHERE resource = ? AND action = 'UPSERT_BATCH' ORDER BY created_at DESC LIMIT 1", kinds[i].resource)
            assertEquals("Processou 0 criações e 1 sobrescritas de ${kinds[i].auditLabel} em lote", audit["details"])
            assertEquals(p.month, audit["period_month"]); assertEquals(p.year, audit["period_year"]); assertEquals(p.sector.name, audit["sector_name"])
        }
    }
    @Test fun `criterio lote de tres grava tres com forma e mensagens reais`() {
        val periods = periods(3)
        val messages = listOf("Lote de compliance processado", "Lote de risco de queda processado", "Lote de risco de lesão por pressão processado")
        for ((i, type) in fieldNames.keys.withIndex()) {
            val result = indicatorBatch(type, periods.map { input(type, it) }); assertStatus(result, 200)
            assertEquals(messages[i], json(result)["message"])
            val d = data(result); assertEquals(listOf("total", "created", "updated", "duplicates", "items"), d.keys.toList())
            assertEquals(3, d["total"]); assertEquals(3, d["created"]); assertEquals(0, d["updated"]); assertEquals(0, d["duplicates"])
            for ((index, item) in (d["items"] as List<*>).withIndex()) {
                val it = item as Map<*, *>; assertEquals(listOf("index", "status", "data", "message"), it.keys.toList())
                assertEquals(index, it["index"]); assertEquals("CREATED", it["status"]); assertNull(it["data"]); assertNull(it["message"])
            }
            assertEquals(3, count(tables[i])); assertEquals(listOf(1, 2, 3), launches.bySectorAndYear(kinds[i], periods[0].sector.id, 2030).map { it.month })
        }
    }
    @Test fun `criterio individual 201 entidade completa sem arredondamento`() {
        val p = periods().single()
        val messages = listOf("Indicador de conformidade salvo com sucesso", "Indicador de risco de queda salvo com sucesso", "Indicador de risco de LPP salvo com sucesso")
        for ((i, type) in fieldNames.keys.withIndex()) {
            val result = post(type, input(type, p)); assertStatus(result, 201)
            val d = data(result)
            val admissionFields = if (type == "compliance") listOf("fallRiskAssessmentAdmission", "pressureInjuryRiskAssessmentAdmission") else emptyList()
            assertEquals(listOf("id", "periodId", "sectorId") + fieldNames.getValue(type) + admissionFields + listOf("createdBy", "createdAt", "updatedAt"), d.keys.toList())
            assertEquals(messages[i], json(result)["message"]); assertEquals(author.toString(), d["createdBy"])
            assertEquals(4, UUID.fromString(d["id"] as String).version())
            assertEquals(d["createdAt"], d["updatedAt"])
            for (field in fieldNames.getValue(type)) assertEquals(12.3456789, d[field])
            admissionFields.forEach { assertNull(d[it]) }
            assertEquals(12.3456789, launches.byPeriod(kinds[i], p.id)!!.values[fieldNames.getValue(type).first()])
        }
    }
    @Test fun `criterio DELETE compliance 204 sem corpo com auditoria`() {
        val p = periods().single(); val created = post("compliance", input("compliance", p)); assertStatus(created, 201)
        val id = data(created)["id"]
        val result = call("DELETE", "/indicators/compliance/$id"); assertStatus(result, 204); assertEquals("", result.response.contentAsString)
        failure(call("GET", "/indicators/compliance/$id"), 404, "NOT_FOUND")
        assertEquals(0, count(tables[0]))
        val audit = jdbc.queryForMap("SELECT * FROM audit_logs WHERE resource = 'ComplianceIndicator' AND action = 'DELETE' ORDER BY created_at DESC LIMIT 1")
        assertEquals(p.sector.name, audit["sector_name"]); assertEquals(p.month, audit["period_month"]); assertEquals(p.year, audit["period_year"])
    }
    @Test fun `criterio excluir setor cascateia periodos e os tres lancamentos`() {
        val p = periods().single()
        val other = sector("Outra Unidade Fictícia"); batch(listOf(other), start = 1, end = 1)
        val q = lookup.listPeriods(other, 2030).single()
        for (type in fieldNames.keys) { assertStatus(post(type, input(type, p)), 201); assertStatus(post(type, input(type, q)), 201) }
        assertStatus(call("DELETE", "/sectors/${p.sector.id}"), 204)
        assertEquals(1, count("periods")); tables.forEach { assertEquals(1, count(it)) }
        for (kind in kinds) { assertNotNull(launches.byPeriod(kind, q.id)); assertEquals(1, launches.bySectorAndYear(kind, other, 2030).size) }
        failure(call("GET", "/periods/${p.id}"), 404, "PERIOD_NOT_FOUND")
    }
    @Test fun `D1 oito campos preservados GET PATCH e batch nullable`() {
        val p = periods().single()
        val input = input("compliance", p) + mapOf("fallRiskAssessmentAdmission" to 42.12345, "pressureInjuryRiskAssessmentAdmission" to 67.89012)
        val created = post("compliance", input); assertStatus(created, 201)
        val id = data(created)["id"]
        assertEquals(data(created), data(call("GET", "/indicators/compliance/$id")))
        val patch = call("PATCH", "/indicators/compliance/$id", body = mapOf("completeWristband" to 99.999, "fallRiskAssessmentAdmission" to 11.1234))
        assertStatus(patch, 200); assertEquals(11.1234, data(patch)["fallRiskAssessmentAdmission"]); assertEquals(67.89012, data(patch)["pressureInjuryRiskAssessmentAdmission"])
        assertEquals(data(created)["createdBy"], data(patch)["createdBy"]); assertEquals(data(created)["createdAt"], data(patch)["createdAt"])
        for (field in listOf("fallRiskAssessmentAdmission", "pressureInjuryRiskAssessmentAdmission")) {
            failure(post("compliance", input + (field to 101)), 400, "VALIDATION_ERROR")
            failure(call("PATCH", "/indicators/compliance/$id", body = mapOf(field to -1)), 400, "VALIDATION_ERROR")
        }
        assertStatus(indicatorBatch("compliance", listOf(input("compliance", p))), 200)
        assertNull(data(call("GET", "/indicators/compliance/$id"))["fallRiskAssessmentAdmission"])
        assertNull(data(call("GET", "/indicators/compliance/$id"))["pressureInjuryRiskAssessmentAdmission"])
    }
    @Test fun `periodo fechado rejeita INSERT UPSERT PATCH DELETE e reabertura permite`() {
        val p = periods().single()
        val c = post("compliance", input("compliance", p)); assertStatus(c, 201); val id = data(c)["id"]
        assertStatus(call("PATCH", "/periods/${p.id}", body = mapOf("status" to "CLOSED")), 200)
        for (type in fieldNames.keys) {
            failure(post(type, input(type, p)), 409, "PERIOD_CLOSED")
            failure(indicatorBatch(type, listOf(input(type, p))), 409, "PERIOD_CLOSED")
        }
        failure(call("PATCH", "/indicators/compliance/$id", body = mapOf("completeWristband" to 70)), 409, "PERIOD_CLOSED")
        failure(call("DELETE", "/indicators/compliance/$id"), 409, "PERIOD_CLOSED")
        assertEquals(data(c), data(call("GET", "/indicators/compliance/$id")))
        assertStatus(call("PATCH", "/periods/${p.id}", body = mapOf("status" to "OPEN")), 200)
        assertStatus(indicatorBatch("compliance", listOf(input("compliance", p))), 200)
    }
    @Test fun `lote atomico em validacao periodo ausente setor divergente e fechado`() {
        val ps = periods(2)
        for ((i, type) in fieldNames.keys.withIndex()) {
            val valid = input(type, ps[0]); val second = input(type, ps[1])
            for ((invalid, status, code) in listOf(
                Triple(second + (fieldNames.getValue(type).last() to 101), 400, "VALIDATION_ERROR"),
                Triple(second + ("periodId" to UUID.randomUUID()), 404, "PERIOD_NOT_FOUND"),
                Triple(second + ("sectorId" to UUID.randomUUID()), 400, "VALIDATION_ERROR"),
            )) {
                failure(indicatorBatch(type, listOf(valid, invalid)), status, code); assertEquals(0, count(tables[i]))
            }
            call("PATCH", "/periods/${ps[1].id}", body = mapOf("status" to "CLOSED"))
            failure(indicatorBatch(type, listOf(valid, second)), 409, "PERIOD_CLOSED"); assertEquals(0, count(tables[i]))
            call("PATCH", "/periods/${ps[1].id}", body = mapOf("status" to "OPEN"))
        }
    }
    @Test fun `GET colecao 405 corpo ausente ou incompleto BAD_REQUEST e lote vazio invalido`() {
        val p = periods().single()
        for (type in fieldNames.keys) {
            failure(call("GET", "/indicators/$type"), 405, "METHOD_NOT_ALLOWED")
            failure(call("POST", "/indicators/$type"), 400, "BAD_REQUEST")
            val required = if (type == "compliance") setOf("periodId", "sectorId") else input(type, p).keys
            for (field in required) {
                val result = post(type, input(type, p).filterKeys { it != field }); failure(result, 400, "BAD_REQUEST"); assertNull(error(result)["details"])
            }
            failure(indicatorBatch(type, emptyList()), 400, "VALIDATION_ERROR")
        }
    }
    @Test fun `compliance novo mes aceita percentuais vazios como o app original`() {
        val p = periods().single()
        val partial = input("compliance", p).filterKeys { it in setOf("periodId", "sectorId", "completeWristband") } + ("handHygieneAdherence" to null)
        val created = post("compliance", partial); assertStatus(created, 201)
        val body = data(created)
        assertEquals(partial["completeWristband"], body["completeWristband"])
        for (field in fieldNames.getValue("compliance") - "completeWristband") assertNull(body[field], field)
    }
    @Test fun `permissoes validacao antes de 403 e 403 antes de busca`() {
        val p = periods().single()
        val removed = jdbc.queryForList("SELECT permission_id FROM role_permissions WHERE role = 'MANAGER' AND permission_id IN (SELECT id FROM permissions WHERE name LIKE '%INDICATOR_%')", UUID::class.java)
        jdbc.update("DELETE FROM role_permissions WHERE role = 'MANAGER' AND permission_id IN (SELECT id FROM permissions WHERE name LIKE '%INDICATOR_%')")
        try {
            for (type in fieldNames.keys) {
                failure(call("POST", "/indicators/$type", manager, input(type, p) + (fieldNames.getValue(type).first() to 101)), 400, "VALIDATION_ERROR")
                val result = call("POST", "/indicators/$type", manager, input(type, p) + ("periodId" to UUID.randomUUID())); failure(result, 403, "ACCESS_DENIED"); assertNull(error(result)["details"])
                failure(call("POST", "/indicators/$type/batch", manager, mapOf("items" to listOf(input(type, p)))), 403, "ACCESS_DENIED")
            }
            val missing = UUID.randomUUID()
            failure(call("GET", "/indicators/compliance/$missing", manager), 403, "ACCESS_DENIED")
            failure(call("DELETE", "/indicators/compliance/$missing", manager), 403, "ACCESS_DENIED")
            failure(call("PATCH", "/indicators/compliance/$missing", manager, mapOf("completeWristband" to 101)), 400, "VALIDATION_ERROR")
            failure(call("PATCH", "/indicators/compliance/$missing", manager, mapOf("completeWristband" to 50)), 403, "ACCESS_DENIED")
        } finally { removed.forEach { jdbc.update("INSERT INTO role_permissions(role, permission_id) VALUES ('MANAGER', ?)", it) } }
    }
    @Test fun `lote repeticao interna DUPLICATE e primeiro valor vence`() {
        val p = periods().single()
        for ((i, type) in fieldNames.keys.withIndex()) {
            val r = indicatorBatch(type, listOf(input(type, p, 10.1), input(type, p, 99.9))); assertStatus(r, 200)
            assertEquals(1, data(r)["created"]); assertEquals(1, data(r)["duplicates"])
            assertEquals("DUPLICATE", ((data(r)["items"] as List<*>)[1] as Map<*, *>)["status"])
            assertEquals(10.1, launches.byPeriod(kinds[i], p.id)!!.values[fieldNames.getValue(type).first()])
        }
    }
    @Test fun `INSERT concorrente retorna 201 e 409 sem duplicar`() {
        val p = periods().single(); val executor = Executors.newFixedThreadPool(2)
        try {
            for ((i, type) in fieldNames.keys.withIndex()) {
                val results = executor.invokeAll(List(2) { Callable { post(type, input(type, p)) } }).map { it.get(30, TimeUnit.SECONDS) }
                assertEquals(listOf(201, 409), results.map { it.response.status }.sorted()); assertEquals(1, count(tables[i]))
                assertEquals(data(results.single { it.response.status == 201 }), (error(results.single { it.response.status == 409 })["details"] as Map<*, *>)["conflictingResource"])
            }
        } finally { executor.shutdownNow() }
    }
    @Test fun `UPsert concorrente nao perde identidade e conta uma criacao e uma atualizacao`() {
        val p = periods().single(); val executor = Executors.newFixedThreadPool(2)
        try {
            for ((i, type) in fieldNames.keys.withIndex()) {
                val results = executor.invokeAll(List(2) { Callable { indicatorBatch(type, listOf(input(type, p))) } }).map { it.get(30, TimeUnit.SECONDS) }
                results.forEach { assertStatus(it, 200) }; assertEquals(1, results.sumOf { data(it)["created"] as Int }); assertEquals(1, results.sumOf { data(it)["updated"] as Int }); assertEquals(1, count(tables[i]))
            }
        } finally { executor.shutdownNow() }
    }
    @Test fun `constraints banco impedem percentual invalido duplicata FK invalida e cascade direto`() {
        val p = periods().single()
        for ((i, type) in fieldNames.keys.withIndex()) {
            assertStatus(post(type, input(type, p)), 201)
            val column = if (i == 0) "complete_wristband" else "assessed_on_admission"
            for (value in listOf(-0.1, 100.1)) assertFailsWith<org.springframework.dao.DataIntegrityViolationException> { jdbc.update("UPDATE ${tables[i]} SET $column = ?", value) }
            assertFailsWith<org.springframework.dao.DataIntegrityViolationException> { jdbc.update("UPDATE ${tables[i]} SET period_id = ?", UUID.randomUUID()) }
            assertFailsWith<org.springframework.dao.DataIntegrityViolationException> { jdbc.update("UPDATE ${tables[i]} SET sector_id = ?", UUID.randomUUID()) }
            assertFailsWith<org.springframework.dao.DataIntegrityViolationException> { jdbc.update("INSERT INTO ${tables[i]} SELECT * FROM ${tables[i]}") }
        }
        jdbc.update("DELETE FROM periods WHERE id = ?", p.id); tables.forEach { assertEquals(0, count(it)) }
    }
    @Test fun `PATCH riscos usa campos parciais percentuais sem arredondar e audita textos reais`() {
        val p = periods().single()
        for ((i, type) in fieldNames.keys.withIndex()) {
            val created = post(type, input(type, p)); assertStatus(created, 201)
            val id = data(created)["id"]
            val field = fieldNames.getValue(type).last()
            failure(call("PATCH", "/indicators/$type/$id", body = mapOf(field to 101)), 400, "VALIDATION_ERROR")
            val patch = call("PATCH", "/indicators/$type/$id", body = mapOf(field to 99.98765)); assertStatus(patch, 200)
            assertEquals(99.98765, data(patch)[field]); assertEquals(data(created)["createdAt"], data(patch)["createdAt"])
            for (other in fieldNames.getValue(type).filterNot { it == field }) assertEquals(data(created)[other], data(patch)[other])
            val entry = jdbc.queryForMap("SELECT * FROM audit_logs WHERE resource = ? AND action = 'UPDATE' ORDER BY created_at DESC LIMIT 1", kinds[i].resource)
            assertEquals(p.month, entry["period_month"]); assertEquals(p.year, entry["period_year"]); assertEquals(p.sector.name, entry["sector_name"])
            assertTrue((entry["details"] as String).contains("12.3456789 → 99.98765"))
        }
    }
    @Test fun `PATCH admissao null explicito limpa enquanto omissao preserva`() {
        val p = periods().single()
        val original = post("compliance", input("compliance", p) + mapOf("fallRiskAssessmentAdmission" to 12.3, "pressureInjuryRiskAssessmentAdmission" to 45.6))
        assertStatus(original, 201); val id = data(original)["id"]
        val patch = call("PATCH", "/indicators/compliance/$id", body = mapOf("fallRiskAssessmentAdmission" to null))
        assertStatus(patch, 200); assertNull(data(patch)["fallRiskAssessmentAdmission"]); assertEquals(45.6, data(patch)["pressureInjuryRiskAssessmentAdmission"])
    }
    @Test fun `falha de auditoria desfaz criacao e sobrescrita do lote inteiro`() {
        val ps = periods(2)
        val first = post("compliance", input("compliance", ps[0])); assertStatus(first, 201)
        val before = launches.byPeriod(kinds[0], ps[0].id)
        val auditsBefore = count("audit_logs")
        jdbc.execute("""
            CREATE FUNCTION reject_fictitious_indicator_audit() RETURNS trigger LANGUAGE plpgsql AS ${'$'}${'$'}
            BEGIN
                IF NEW.resource = 'ComplianceIndicator' AND NEW.action = 'UPSERT_BATCH' THEN RAISE EXCEPTION 'Falha fictícia'; END IF;
                RETURN NEW;
            END ${'$'}${'$'}
        """)
        jdbc.execute("CREATE TRIGGER reject_fictitious_indicator_audit BEFORE INSERT ON audit_logs FOR EACH ROW EXECUTE FUNCTION reject_fictitious_indicator_audit()")
        try {
            failure(indicatorBatch("compliance", listOf(input("compliance", ps[0], 99.9), input("compliance", ps[1]))), 500, "INTERNAL_ERROR")
            assertEquals(before, launches.byPeriod(kinds[0], ps[0].id)); assertNull(launches.byPeriod(kinds[0], ps[1].id))
            assertEquals(1, count(tables[0])); assertEquals(auditsBefore, count("audit_logs"))
        } finally {
            jdbc.execute("DROP TRIGGER reject_fictitious_indicator_audit ON audit_logs")
            jdbc.execute("DROP FUNCTION reject_fictitious_indicator_audit()")
        }
    }
    @Test fun `FK composta impede setor existente divergente do periodo`() {
        val p = periods().single(); val other = sector("Outra Unidade Fictícia")
        for ((i, type) in fieldNames.keys.withIndex()) {
            assertStatus(post(type, input(type, p)), 201)
            assertFailsWith<org.springframework.dao.DataIntegrityViolationException> { jdbc.update("UPDATE ${tables[i]} SET sector_id = ?", other) }
        }
    }

}
