package com.nsp.dashboard.reporting.adapter.rest

import com.nsp.dashboard.TestcontainersConfiguration
import com.nsp.dashboard.identity.domain.*
import com.nsp.dashboard.identity.usecase.port.*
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
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper
import java.nio.file.Path
import java.time.Instant
import java.util.UUID
import kotlin.test.*

@SpringBootTest(properties = ["nsp.ai.provider=none"])
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class ReportingAcceptanceTest {
    @Autowired lateinit var mvc: MockMvc
    @Autowired lateinit var mapper: ObjectMapper
    @Autowired lateinit var users: UserRepositoryPort
    @Autowired lateinit var passwords: PasswordHasherPort
    @Autowired lateinit var permissions: PermissionRepositoryPort
    @Autowired lateinit var jdbc: JdbcTemplate
    private lateinit var admin: String
    private lateinit var manager: String
    private lateinit var sector: UUID
    private lateinit var period: UUID
    private lateinit var total: UUID
    private lateinit var compliance: UUID

    @BeforeEach fun setup() {
        jdbc.update("DELETE FROM periods"); jdbc.update("DELETE FROM sectors")
        jdbc.update("DELETE FROM classifications"); jdbc.update("DELETE FROM professional_categories")
        val password = "senha-ficticia-123"
        fun account(role: Role): String {
            val u = users.save(User.create("Usuário Fictício", "${UUID.randomUUID()}@exemplo.test", passwords.hash(password), role, null, Instant.now()))
            return json(call("/auth/login", token = null, method = "POST", body = mapOf("email" to u.email, "password" to password)))["data"]["token"].asString()
        }
        admin = account(Role.ADMIN); manager = account(Role.MANAGER)
    }
    private fun call(path: String, token: String? = admin, method: String = "GET", body: Any? = null): MvcResult {
        val b = request(HttpMethod.valueOf(method), "/api/v1$path").contextPath("/api/v1")
        token?.let { b.header("Authorization", "Bearer $it") }
        body?.let { b.contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(it)) }
        return mvc.perform(b).andReturn()
    }
    private fun json(r: MvcResult): JsonNode = mapper.readTree(r.response.contentAsString)
    private fun data(r: MvcResult): JsonNode { status(r, 200); return json(r)["data"] }
    private fun status(r: MvcResult, expected: Int) = assertEquals(expected, r.response.status, r.response.contentAsString)
    private fun bad(path: String): JsonNode {
        val r = call(path); status(r, 400); assertEquals("BAD_REQUEST", json(r)["error"]["code"].asString()); return json(r)["error"]
    }
    private fun seed() {
        sector = UUID.randomUUID(); period = UUID.randomUUID(); total = UUID.randomUUID(); compliance = UUID.randomUUID()
        jdbc.update("INSERT INTO sectors(id,name,active,created_at,updated_at) VALUES (?, 'Setor Fictício',true,now(),now())", sector)
        jdbc.update("INSERT INTO periods(id,sector_id,month,year,status,active,created_at,updated_at) VALUES (?,?,1,2030,'OPEN',true,now(),now())", period, sector)
        jdbc.update("INSERT INTO notification_totals(id,sector_id,period_id,total_quantity,created_at,updated_at) VALUES (?,?,?,10,now(),now())",total,sector,period)
        jdbc.update("INSERT INTO compliance_indicators(id,sector_id,period_id,complete_wristband,patient_communication,medication_identified,hand_hygiene_adherence,fall_risk_assessment,pressure_injury_risk_assessment,fall_risk_assessment_admission,pressure_injury_risk_assessment_admission,created_at,updated_at) VALUES (?,?,?,99,98,97,96,95,94,93,92,now(),now())",compliance,sector,period)
        jdbc.update("INSERT INTO fall_risk_assessments(id,sector_id,period_id,assessed_on_admission,high_risk,medium_risk,low_risk,created_at,updated_at) VALUES (?,?,?,90,20,30,40,now(),now())",UUID.randomUUID(),sector,period)
        jdbc.update("INSERT INTO pressure_injury_risk_assessments(id,sector_id,period_id,assessed_on_admission,very_high,high_risk,medium_risk,low_risk,moderate_risk,not_assessed,created_at,updated_at) VALUES (?,?,?,90,5,10,15,20,25,25,now(),now())",UUID.randomUUID(),sector,period)
        jdbc.update("INSERT INTO self_notifications(id,sector_id,period_id,notification_quantity,notification_percentage,created_at,updated_at) VALUES (?,?,?,2,99,now(),now())",UUID.randomUUID(),sector,period)
        jdbc.update("INSERT INTO adverse_events(id,sector_id,period_id,quantity_cases,quantity_notifications,created_at,updated_at) VALUES (?,?,?,5,2,now(),now())",UUID.randomUUID(),sector,period)
        val c = UUID.randomUUID(); val pc = UUID.randomUUID()
        jdbc.update("INSERT INTO classifications(id,name,active,created_at,updated_at) VALUES (?,'Classe Fictícia',true,now(),now())",c)
        jdbc.update("INSERT INTO professional_categories(id,name,active,created_at,updated_at) VALUES (?,'Categoria Fictícia',true,now(),now())",pc)
        jdbc.update("INSERT INTO notifications_by_classification(id,sector_id,period_id,classification_id,quantity,created_at,updated_at) VALUES (?,?,?,?,10,now(),now())",UUID.randomUUID(),sector,period,c)
        jdbc.update("INSERT INTO notifications_by_professional_category(id,sector_id,period_id,professional_category_id,quantity,created_at,updated_at) VALUES (?,?,?,?,10,now(),now())",UUID.randomUUID(),sector,period,pc)
        jdbc.update("INSERT INTO notifications_by_description(id,sector_id,period_id,description,description_quantity,created_at,updated_at) VALUES (?,?,?,'Evento Fictício',10,now(),now())",UUID.randomUUID(),sector,period)
    }
    private fun dashboard(token: String = admin) = data(call("/reports/dashboard?years=2030&sectorId=$sector",token))[0]["periods"]
    private fun monthly(route: String, token: String = admin) = data(call("/reports/$route?sectorId=$sector&year=2030", token))

    @Test fun `analise desabilitada retorna envelope e validacao de fatos`() {
        val valid = mapOf("sectorName" to "UTI", "periodLabel" to "janeiro", "comparisonYear" to 2025, "facts" to mapOf("value" to 68.5))
        val result = call("/reports/analysis", manager, method = "POST", body = valid)
        status(result, 200)
        val response = data(result)
        assertEquals("UNAVAILABLE", response["status"].asString())
        assertEquals("DISABLED", response["reason"].asString())
        assertTrue(response["summary"].isNull); assertTrue(response["model"].isNull)
        assertEquals(0, response["recommendations"].size())
        val tooDeep = (1..8).fold<Int, Any>(mapOf("value" to 1)) { nested, _ -> mapOf("child" to nested) }
        for (invalid in listOf(valid + ("facts" to emptyList<Any>()), valid + ("facts" to null),
            valid + ("facts" to mapOf("text" to "á".repeat(25000))), valid + ("facts" to tooDeep),
            valid + ("sectorName" to ""), valid + ("periodLabel" to "a".repeat(81)), valid + ("comparisonYear" to 1999))) {
            val rejected = call("/reports/analysis", manager, method = "POST", body = invalid)
            status(rejected, 400)
            assertEquals("VALIDATION_ERROR", json(rejected)["error"]["code"].asString())
            assertTrue(json(rejected)["error"]["details"]["fields"].isArray)
        }
    }
    @Test fun `analise exige autenticacao e permissao report view`() {
        val body = mapOf("sectorName" to "UTI", "periodLabel" to "janeiro", "comparisonYear" to 2025, "facts" to emptyMap<String, Any>())
        status(call("/reports/analysis", token = null, method = "POST", body = body), 401)
        val permission = permissions.findByRole(Role.MANAGER).single { it.name == "REPORT_VIEW" }
        permissions.revoke(Role.MANAGER, permission.id)
        try { status(call("/reports/analysis", manager, method = "POST", body = body), 403) }
        finally { permissions.grant(Role.MANAGER, permission.id) }
    }
    @Test fun `criterio 1 years ausente informa List`() {
        val r = call("/reports/dashboard"); status(r,400)
        val actual = json(r)["error"]
        val reference = mapper.readTree(Path.of("../analise/api/reports_dashboard.json").toFile())["error"]
        assertEquals("years", actual["details"]["parameter"].asString()); assertEquals("List", actual["details"]["expectedType"].asString())
        assertSameShape(reference, actual)
    }
    @Test fun `criterio 2 tres anos devolvem erro sem details`() { assertTrue(bad("/reports/dashboard?years=2030,2031,2032")["details"].isNull) }
    @Test fun `criterio 3 anos repetidos devolvem erro sem details`() { assertTrue(bad("/reports/dashboard?years=2030,2030")["details"].isNull) }
    @Test fun `criterio 4 anos fora da faixa devolvem erro sem details`() {
        assertTrue(bad("/reports/dashboard?years=1999")["details"].isNull); assertTrue(bad("/reports/dashboard?years=2101")["details"].isNull)
        status(call("/reports/dashboard?years=2000,2100"),200)
    }
    @Test fun `criterio 5 validacoes nao usam mensagens do cliente`() {
        for (years in listOf("2030,2031,2032", "2030,2030", "1999")) assertEquals("Requisição inválida", bad("/reports/dashboard?years=$years")["message"].asString())
    }
    @Test fun `criterio 6 dashboard lista mensal objeto e percentuais gravados`() {
        seed()
        assertTrue(data(call("/reports/dashboard?years=2030&sectorId=$sector")).isArray)
        assertTrue(monthly("notifications/total").isObject)
        val p = dashboard()[0]
        assertEquals(99.0,p["complianceIndicator"]["completeWristband"].asDouble())
        assertEquals(93.0,p["complianceIndicator"]["fallRiskAssessmentAdmission"].asDouble())
        assertEquals(99.0,p["selfNotification"]["notificationPercentage"].asDouble())
        assertEquals(10,p["notificationsTotal"]["totalQuantity"].asInt())
    }
    @Test fun `contrato compara chaves ordem tipos e meses vazios com acervo`() {
        seed()
        val root = Path.of("../analise/dados/reports")
        fun reference(directory: String): JsonNode = java.nio.file.Files.list(root.resolve(directory)).use { stream ->
            mapper.readTree(stream.filter { it.toString().endsWith(".json") }.findFirst().orElseThrow().toFile())
        }
        val actual = data(call("/reports/dashboard?years=2030&sectorId=$sector"))
        assertSameShape(reference("dashboard")[0]["periods"][0],actual[0]["periods"][0])
        val routes = listOf("notifications/total", "notifications/classification", "notifications/description", "notifications/professional-category", "self-notifications", "indicators/compliance", "indicators/fall-risk", "indicators/pressure-injury")
        for (route in routes) {
            val expected = reference(route.replace('/', '-')); val response = monthly(route)
            assertEquals(expected.properties().map { it.key }, response.properties().map { it.key })
            assertSameShape(expected["data"]["1"], response["data"]["1"])
            assertSameShape(expected["data"]["12"], response["data"]["12"])
        }
        val refAudit = reference("consistency-audit")
        val audit = data(call("/reports/notifications/consistency-audit?year=2030"))
        assertSameShape(refAudit["summary"], audit["summary"]); assertSameShape(refAudit["rows"][0],audit["rows"][0])
    }
    /** Extrai apenas forma: nenhum valor do acervo vira fixture ou resultado esperado. */
    private fun assertSameShape(expected: JsonNode, actual: JsonNode) {
        when {
            expected.isObject -> {
                val expectedKeys = expected.properties().map { it.key }
                val actualKeys = actual.properties().map { it.key }.filter { it !in setOf("fallRiskAssessmentAdmission", "pressureInjuryRiskAssessmentAdmission") }
                assertEquals(expectedKeys,actualKeys)
                expectedKeys.forEach { if (it !in setOf("createdBy", "createdAt", "updatedAt")) assertSameShape(expected[it], actual[it]) else assertTrue(actual[it].isNull || actual[it].isString) }
            }
            expected.isArray -> { assertTrue(actual.isArray); if (!expected.isEmpty && !actual.isEmpty) assertSameShape(expected[0],actual[0]) else if (expected.isEmpty) assertTrue(actual.isEmpty) }
            expected.isNull -> Unit // Autor/timestamps ausentes na coleta podem existir nos lançamentos novos.
            expected.isNumber -> assertTrue(actual.isNumber)
            expected.isString -> assertTrue(actual.isString)
            expected.isBoolean -> assertTrue(actual.isBoolean)
        }
    }
    @Test fun `meses sem periodo nao inventam registro e preservam doze meses`() {
        seed(); val months = dashboard()
        assertEquals(12,months.size()); assertTrue(months[11]["complianceIndicator"].isNull)
        assertTrue(months[11]["notificationsByClassification"].isEmpty)
        assertTrue(monthly("notifications/total")["data"]["12"]["notification"].isNull)
        assertEquals((1..12).map { it.toString() },monthly("notifications/total")["data"].properties().map { it.key })
    }
    @Test fun `dashboard geral agrega contagens nomes e percentuais existentes`() {
        seed()
        val other = UUID.randomUUID(); val otherPeriod = UUID.randomUUID()
        jdbc.update("INSERT INTO sectors(id,name,active,created_at,updated_at) VALUES (?,'Outro Setor Fictício',true,now(),now())",other)
        jdbc.update("INSERT INTO periods(id,sector_id,month,year,status,active,created_at,updated_at) VALUES (?,?,1,2030,'OPEN',true,now(),now())",otherPeriod,other)
        jdbc.update("INSERT INTO notification_totals(id,sector_id,period_id,total_quantity,created_at,updated_at) VALUES (?,?,?,20,now(),now())",UUID.randomUUID(),other,otherPeriod)
        jdbc.update("INSERT INTO notifications_by_description(id,sector_id,period_id,description,description_quantity,created_at,updated_at) VALUES (?,?,?,'Evento Fictício',20,now(),now())",UUID.randomUUID(),other,otherPeriod)
        val r = data(call("/reports/dashboard?years=2030,2031")); assertEquals(2,r.size()); assertTrue(r[0]["sectorId"].isNull)
        val p = r[0]["periods"][0]; assertEquals("AGGREGATED",p["status"].asString())
        assertEquals(30,p["notificationsTotal"]["totalQuantity"].asInt()); assertEquals(99.0,p["complianceIndicator"]["completeWristband"].asDouble())
        assertEquals(1,p["notificationsByDescription"].size()); assertEquals(30,p["notificationsByDescription"][0]["descriptionQuantity"].asInt())
        assertTrue(r[1]["periods"][0]["notificationsTotal"].isNull)
    }
    @Test fun `auditoria usa quantidades e resumo inclui somente setores com doze meses conformes`() {
        seed(); var r = data(call("/reports/notifications/consistency-audit?year=2030"))
        assertEquals(10,r["rows"][0]["comparisons"][0]["filled"].asInt()); assertEquals(3,r["summary"]["reconciledBases"].asInt())
        assertEquals(0,r["summary"]["fullyCompliantSectors"].asInt())
        jdbc.update("UPDATE notifications_by_description SET description_quantity=8")
        jdbc.update("UPDATE notifications_by_classification SET quantity=12")
        r = data(call("/reports/notifications/consistency-audit?year=2030"))
        assertEquals("CRITICO",r["rows"][0]["status"].asString()); assertEquals(33,r["rows"][0]["conformity"].asInt())
        assertEquals(2,r["summary"]["aggregateDeficit"].asInt()); assertEquals(2,r["summary"]["aggregateExcess"].asInt())
        assertEquals("PENDENTE",r["rows"][1]["status"].asString())
    }
    @Test fun `resumo conta setor com doze competencias conciliadas`() {
        seed()
        for (month in 2..12) {
            val p = UUID.randomUUID()
            jdbc.update("INSERT INTO periods(id,sector_id,month,year,status,active,created_at,updated_at) VALUES (?,?,?,2030,'OPEN',true,now(),now())",p,sector,month)
            jdbc.update("INSERT INTO notification_totals(id,sector_id,period_id,total_quantity,created_at,updated_at) VALUES (?,?,?,10,now(),now())",UUID.randomUUID(),sector,p)
            jdbc.update("INSERT INTO notifications_by_description(id,sector_id,period_id,description,description_quantity,created_at,updated_at) VALUES (?,?,?,'Evento Fictício',10,now(),now())",UUID.randomUUID(),sector,p)
            jdbc.update("INSERT INTO notifications_by_classification(id,sector_id,period_id,classification_id,quantity,created_at,updated_at) SELECT ?,sector_id,?,classification_id,quantity,now(),now() FROM notifications_by_classification WHERE period_id=?",UUID.randomUUID(),p,period)
            jdbc.update("INSERT INTO notifications_by_professional_category(id,sector_id,period_id,professional_category_id,quantity,created_at,updated_at) SELECT ?,sector_id,?,professional_category_id,quantity,now(),now() FROM notifications_by_professional_category WHERE period_id=?",UUID.randomUUID(),p,period)
        }
        val r = data(call("/reports/notifications/consistency-audit?year=2030"))
        assertEquals(1,r["summary"]["fullyCompliantSectors"].asInt())
        assertEquals(36,r["summary"]["reconciledBases"].asInt())
        assertTrue(r["rows"].all { it["status"].asString() == "CONFORME" })
    }
    @Test fun `auditoria diferencia fonte ausente zero explicito e registro ausente`() {
        seed()
        jdbc.update("DELETE FROM notification_totals")
        var r = data(call("/reports/notifications/consistency-audit?year=2030"))["rows"][0]
        assertEquals("SEM_FONTE",r["status"].asString()); assertTrue(r["comparisons"][0]["filled"].isNull)
        jdbc.update("INSERT INTO notification_totals(id,sector_id,period_id,total_quantity,created_at,updated_at) VALUES (?,?,?,0,now(),now())",total,sector,period)
        jdbc.update("DELETE FROM notifications_by_description"); jdbc.update("DELETE FROM notifications_by_classification"); jdbc.update("DELETE FROM notifications_by_professional_category")
        r = data(call("/reports/notifications/consistency-audit?year=2030"))["rows"][0]
        assertEquals("ZERO",r["expected"]["state"].asString()); assertEquals("PENDENTE",r["status"].asString())
        assertEquals("RECORD_MISSING",r["comparisons"][0]["state"].asString()); assertEquals(0,r["divergentBases"].asInt())
    }
    @Test fun `permissoes manager le relatorios e nao auditoria e recusas precedem busca`() {
        seed(); status(call("/reports/dashboard?years=2030",manager),200)
        monthly("notifications/total",manager)
        status(call("/reports/notifications/consistency-audit?year=2030",manager),403)
        val permission = permissions.findByRole(Role.MANAGER).single { it.name == "REPORT_VIEW" }
        permissions.revoke(Role.MANAGER,permission.id)
        try { val r = call("/reports/notifications/total?sectorId=${UUID.randomUUID()}&year=2030",manager)
            status(r,403); assertTrue(json(r)["error"]["details"].isNull)
        } finally { permissions.grant(Role.MANAGER,permission.id) }
    }
    @Test fun `parametros obrigatorios tipos e setor inexistente`() {
        bad("/reports/notifications/total?year=2030"); bad("/reports/notifications/total?sectorId=${UUID.randomUUID()}")
        bad("/reports/dashboard?years=texto"); bad("/reports/indicators/compliance?sectorId=invalido&year=2030")
        status(call("/reports/indicators/compliance?sectorId=${UUID.randomUUID()}&year=2030"),404)
    }
    @Test fun `alteracoes remocoes e cascata aparecem imediatamente sem alterar auditoria`() {
        seed()
        val auditBefore = jdbc.queryForObject("SELECT count(*) FROM audit_logs", Long::class.java)
        dashboard(); monthly("indicators/compliance"); data(call("/reports/notifications/consistency-audit?year=2030"))
        assertEquals(auditBefore,jdbc.queryForObject("SELECT count(*) FROM audit_logs",Long::class.java))
        status(call("/notifications/totals/$total",method="PATCH",body=mapOf("totalQuantity" to 20)),200)
        assertEquals(20,dashboard()[0]["notificationsTotal"]["totalQuantity"].asInt())
        status(call("/indicators/compliance/$compliance",method="DELETE"),204)
        assertTrue(dashboard()[0]["complianceIndicator"].isNull)
        status(call("/sectors/$sector",method="DELETE"),204)
        assertTrue(data(call("/reports/dashboard?years=2030"))[0]["periods"][0]["notificationsTotal"].isNull)
        status(call("/reports/notifications/total?sectorId=$sector&year=2030"),404)
    }
    @Test fun `rotas de navegacao e detalhe de papel sem consumo HTTP continuam ausentes`() {
        for (route in listOf("/dashboard","/indicators","/notifications","/registers","/serie-historica","/changelog","/roles/ADMIN")) status(call(route),404)
    }
}
