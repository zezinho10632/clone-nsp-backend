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
import java.time.Instant
import java.util.UUID
import kotlin.test.*

/** Metas do Dashboard por mês e "de onde vem este número", pela API de verdade (banco real, sem mocks). */
@SpringBootTest(properties = ["nsp.ai.provider=none"])
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class DashboardGoalsAcceptanceTest {
    @Autowired lateinit var mvc: MockMvc
    @Autowired lateinit var mapper: ObjectMapper
    @Autowired lateinit var users: UserRepositoryPort
    @Autowired lateinit var passwords: PasswordHasherPort
    @Autowired lateinit var jdbc: JdbcTemplate
    private lateinit var admin: String
    private lateinit var manager: String
    private lateinit var adminId: UUID
    private val sector = UUID.randomUUID()
    private val sectorName = "Unidade Fictícia ${UUID.randomUUID().toString().take(6)}"

    @BeforeEach fun setup() {
        jdbc.update("DELETE FROM dashboard_goals WHERE valid_from IS NOT NULL")
        jdbc.update("DELETE FROM periods"); jdbc.update("DELETE FROM sectors")
        fun account(role: Role): Pair<UUID, String> {
            val u = users.save(User.create("Usuário Fictício", "${UUID.randomUUID()}@exemplo.test", passwords.hash("senha-ficticia-123"), role, null, Instant.now()))
            return u.id to json(call("/auth/login", token = null, method = "POST", body = mapOf("email" to u.email, "password" to "senha-ficticia-123")))["data"]["token"].asString()
        }
        account(Role.ADMIN).let { adminId = it.first; admin = it.second }; manager = account(Role.MANAGER).second
        jdbc.update("INSERT INTO sectors(id,name,active,created_at,updated_at) VALUES (?,?,true,now(),now())", sector, sectorName)
    }
    private fun call(path: String, token: String? = admin, method: String = "GET", body: Any? = null): MvcResult {
        val b = request(HttpMethod.valueOf(method), "/api/v1$path").contextPath("/api/v1")
        token?.let { b.header("Authorization", "Bearer $it") }
        body?.let { b.contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(it)) }
        return mvc.perform(b).andReturn()
    }
    private fun json(r: MvcResult): JsonNode = mapper.readTree(r.response.contentAsString)
    private fun data(r: MvcResult): JsonNode { assertEquals(200, r.response.status, r.response.contentAsString); return json(r)["data"] }
    private fun goalsAt(competence: String, token: String = admin) = data(call("/reports/goals?competence=$competence", token))["goals"].associate { it["indicator"].asString() to it["inForce"]["value"].asInt() }
    private fun period(month: Int, year: Int = 2025): UUID = UUID.randomUUID().also {
        jdbc.update("INSERT INTO periods(id,sector_id,month,year,status,active,created_at,updated_at) VALUES (?,?,?,?,'OPEN',true,now(),now())", it, sector, month, year)
    }
    private fun wristband(period: UUID, value: Int) = jdbc.update("INSERT INTO compliance_indicators(id,sector_id,period_id,complete_wristband,created_at,updated_at) VALUES (?,?,?,?,now(),now())", UUID.randomUUID(), sector, period, value)
    private fun audit(action: String, resource: String, sector: String?, month: Int, who: String) = jdbc.update(
        "INSERT INTO audit_logs(id,user_id,user_email,user_name,period_month,period_year,sector_name,action,resource,details,created_at) VALUES (?,?,'p@exemplo.test',?,?,2025,?,?,?,'detalhe',now() + interval '1 minute')",
        UUID.randomUUID(), adminId, who, month, sector, action, resource)

    @Test fun `sem ninguem mudar, todo mes tem as metas de hoje`() {
        val today = mapOf("completeWristband" to 90, "patientCommunication" to 80, "medicationIdentified" to 90, "handHygieneAdherence" to 90,
            "fallRiskAssessmentAdmission" to 95, "fallRiskAssessment" to 80, "pressureInjuryRiskAssessmentAdmission" to 95, "pressureInjuryRiskAssessment" to 80)
        for (month in listOf("2024-01", "2026-12", "2030-06")) assertEquals(today, goalsAt(month), month)
        assertEquals(400, call("/reports/goals?competence=2026-13").response.status)
        assertEquals(401, call("/reports/goals?competence=2026-12", token = null).response.status)
    }
    @Test fun `administrador ensaia e grava, a meta vale a partir do mes escolhido e fica no historico e na auditoria`() {
        val p1 = period(1); val p2 = period(2); val p3 = period(3)
        wristband(p1, 99); wristband(p2, 85); wristband(p3, 70)
        val body = mapOf("value" to 80, "validFrom" to "2025-02")
        val check = data(call("/reports/goals/completeWristband/check", method = "POST", body = body))
        assertEquals(listOf("2025-02", "2025-03"), check["months"].toList().map<JsonNode, String> { it["competence"].asString() })
        assertEquals("NEAR", check["months"][0]["before"].asString()); assertEquals("ON_GOAL", check["months"][0]["after"].asString())
        assertEquals(90, goalsAt("2025-03")["completeWristband"], "o ensaio não grava")
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE resource = 'DashboardGoal'", Int::class.java))

        val put = call("/reports/goals/completeWristband", method = "PUT", body = body)
        assertEquals(200, put.response.status, put.response.contentAsString)
        assertEquals(90, goalsAt("2025-01")["completeWristband"], "mês anterior não muda")
        assertEquals(80, goalsAt("2025-02")["completeWristband"]); assertEquals(80, goalsAt("2026-12")["completeWristband"])
        assertEquals(80, goalsAt("2025-02")["patientCommunication"], "outras metas não mudam")
        val state = data(call("/reports/goals?competence=2025-02"))["goals"].single { it["indicator"].asString() == "completeWristband" }
        assertEquals(listOf(90, 80), state["history"].toList().map<JsonNode, Int> { it["value"].asInt() })
        assertEquals("Usuário Fictício", state["inForce"]["changedByName"].asString()); assertEquals("2025-02", state["inForce"]["validFrom"].asString())
        val details = jdbc.queryForObject("SELECT details FROM audit_logs WHERE resource = 'DashboardGoal' AND action = 'UPDATE'", String::class.java)!!
        assertTrue(details.contains("90% → 80%") && details.contains("2025-02"), details)
    }
    @Test fun `gestor le as metas mas nao muda nem ensaia`() {
        assertEquals(90, goalsAt("2026-12", manager)["completeWristband"])
        val body = mapOf("value" to 80, "validFrom" to "2026-12")
        assertEquals(403, call("/reports/goals/completeWristband", manager, "PUT", body).response.status)
        assertEquals(403, call("/reports/goals/completeWristband/check", manager, "POST", body).response.status)
        assertEquals(400, call("/reports/goals/completeWristband", admin, "PUT", mapOf("value" to 101, "validFrom" to "2026-12")).response.status)
        assertEquals(400, call("/reports/goals/completeWristband", admin, "PUT", mapOf("value" to 90, "validFrom" to "2026-12")).response.status)
    }
    @Test fun `a tela de metas e exclusiva do administrador e o ADMIN tem a permissao`() {
        val screen = ScreenCatalog.require("metas-dashboard")
        assertTrue(screen.adminOnly); assertEquals(setOf("DASHBOARD_GOALS_MANAGE"), screen.permissions)
    }
    @Test fun `de onde vem o numero lê so o que esta gravado`() {
        val p1 = period(1); val p2 = period(2); val p3 = period(3); val p4 = period(4)
        wristband(p1, 90); wristband(p2, 90); wristband(p3, 90)
        audit("UPSERT_BATCH", "SpreadsheetImport", null, 1, "Quem Carregou")
        audit("UPDATE", "ComplianceIndicator", sectorName, 2, "Quem Digitou")
        // mês 3: registro sem nenhuma trilha; mês 4: sem lançamento
        val origins = data(call("/reports/number-origin?sectorId=$sector&year=2025&from=1&to=4")).associateBy { it["month"].asInt() }
        assertEquals("SPREADSHEET", origins[1]!!["kind"].asString()); assertEquals("Quem Carregou", origins[1]!!["byName"].asString())
        assertEquals("MANUAL", origins[2]!!["kind"].asString()); assertEquals("Quem Digitou", origins[2]!!["byName"].asString())
        assertEquals("NOT_RECORDED", origins[3]!!["kind"].asString()); assertTrue(origins[3]!!["byName"].isNull)
        assertEquals("NO_DATA", origins[4]!!["kind"].asString())
        jdbc.update("INSERT INTO indicator_monitoring_sources(period_id, updated_by, updated_at) VALUES (?, ?, now())", p3, adminId)
        assertEquals("MONITORING", data(call("/reports/number-origin?sectorId=$sector&year=2025&from=3&to=3"))[0]["kind"].asString())
        assertEquals(400, call("/reports/number-origin?sectorId=$sector&year=2025&from=5&to=4").response.status)
        assertEquals(200, call("/reports/number-origin?sectorId=$sector&year=2025&from=1&to=1", manager).response.status)
    }
}
