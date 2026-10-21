package com.nsp.dashboard.xray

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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper
import java.time.Instant
import java.util.UUID
import kotlin.test.*

@SpringBootTest(properties=["nsp.ai.provider=none"])
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class XrayAcceptanceTest {
    @Autowired lateinit var mvc: MockMvc
    @Autowired lateinit var mapper: ObjectMapper
    @Autowired lateinit var users: UserRepositoryPort
    @Autowired lateinit var passwords: PasswordHasherPort
    @Autowired lateinit var jdbc: JdbcTemplate
    private lateinit var admin: String
    private lateinit var manager: String
    private lateinit var collaborator: String
    private lateinit var sector: UUID
    private fun call(path: String, method: String="GET", body: Any?=null, token: String?=admin, expected: Int=200): JsonNode {
        val b=request(HttpMethod.valueOf(method),"/api/v1$path").contextPath("/api/v1")
        token?.let { b.header("Authorization","Bearer $it") }
        body?.let { b.contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(it)) }
        val r=mvc.perform(b).andReturn(); assertEquals(expected,r.response.status,r.response.contentAsString)
        return mapper.readTree(r.response.contentAsString)
    }
    @BeforeEach fun setup() {
        fun account(role: Role): String {
            val password="senha-ficticia-123"
            val u=users.save(User.create("Autor Fictício","${UUID.randomUUID()}@exemplo.test",passwords.hash(password),role,null,Instant.now()))
            return call("/auth/login","POST",mapOf("email" to u.email,"password" to password),token=null)["data"]["token"].asString()
        }
        admin=account(Role.ADMIN); manager=account(Role.MANAGER); collaborator=account(Role.COLLABORATOR)
        sector=UUID.randomUUID(); val period=UUID.randomUUID()
        jdbc.update("INSERT INTO sectors(id,name,active,created_at,updated_at) VALUES (?,?,true,now(),now())",sector,"UNIDADE TESTE ${UUID.randomUUID()}")
        jdbc.update("INSERT INTO periods(id,sector_id,month,year,status,active,created_at,updated_at) VALUES (?,?,1,2030,'OPEN',true,now(),now())",period,sector)
        jdbc.update("INSERT INTO compliance_indicators(id,period_id,sector_id,complete_wristband,patient_communication,medication_identified,hand_hygiene_adherence,fall_risk_assessment,pressure_injury_risk_assessment,fall_risk_assessment_admission,pressure_injury_risk_assessment_admission,created_at,updated_at) VALUES (?,?,?,60,81,82,83,84,85,96,97,now(),now())",UUID.randomUUID(),period,sector)
    }
    @Test fun `API persiste snapshots trata reabre audita e resiste exclusao do setor`() {
        val input=mapOf("year" to 2030,"from" to 1,"to" to 1,"sectorId" to sector)
        val first=call("/xray/runs","POST",input)["data"]; val id=first["id"].asString()
        assertEquals(first,call("/xray/runs/$id")["data"])
        assertEquals("regras",first["narrativeSource"].asString()); assertEquals("Sistema (Raio-X)",first["narrativeBy"].asString())
        assertEquals(96.0,first["panorama"][0]["cells"]["queda_adm"]["v"].asDouble())
        val finding=first["findings"].first { it["code"].asString()=="FORA_DA_META" }
        val fid=finding["id"].asString()
        val bad=call("/xray/findings/$fid/action","POST",mapOf("status" to "resolvido"),expected=400)
        assertEquals("Escreva o que foi feito ou verificado (mínimo de 5 caracteres)",bad["error"]["message"].asString())
        call("/xray/findings/$fid/action","POST",mapOf("status" to "resolvido","note" to "Conferido com origem"))
        val second=call("/xray/runs","POST",input)["data"]
        val again=second["findings"].first { it["fp"]==finding["fp"] }
        assertTrue(again["reopened"].asBoolean()); assertTrue(again["recurrent"].asBoolean()); assertEquals(2,again["seen"].asInt())
        assertEquals("aberto",again["status"].asString()); assertEquals(id,second["previous"]["id"].asString())
        assertEquals(2,call("/xray/findings/$fid")["data"]["occurrences"].size())
        val before=jdbc.queryForObject("SELECT count(*) FROM xray_events",Long::class.java)
        call("/xray/runs/$id/reading","POST",mapOf("source" to "ia"),expected=503)
        assertEquals(before,jdbc.queryForObject("SELECT count(*) FROM xray_events",Long::class.java))
        call("/xray/runs/$id/reading","POST",mapOf("source" to "regras"))
        call("/xray/runs/$id/reports","POST",mapOf("filename" to "teste.pdf","pages" to 2))
        assertEquals(1,call("/xray/runs/$id")["data"]["reports"].size())
        assertTrue(call("/xray/history?kind=relatorio")["data"].all { it["kind"].asString()=="relatorio" })
        assertTrue(call("/xray/runs")["data"].size()<=60)
        assertEquals(2L,jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE action='XRAY_RUN' AND details LIKE ?",Long::class.java,"%${first["scopeLabel"].asString()}%"))
        jdbc.update("DELETE FROM sectors WHERE id=?",sector)
        assertEquals(first["scopeLabel"],call("/xray/runs/$id")["data"]["scopeLabel"])
        assertEquals(4,jdbc.queryForObject("SELECT count(DISTINCT action) FROM audit_logs WHERE action LIKE 'XRAY_%'",Int::class.java))
    }
    @Test fun `perfis sem acesso recebem 403 antes de procurar execucao e admin recebe erros do motor`() {
        val id=UUID.randomUUID()
        for(token in listOf(manager,collaborator)) {
            for(path in listOf("/xray/runs","/xray/runs/$id","/xray/findings/$id","/xray/history")) call(path,token=token,expected=403)
            for((path,body) in listOf("/xray/runs" to mapOf("year" to 2030),"/xray/runs/$id/reading" to mapOf("source" to "regras"),"/xray/runs/$id/reports" to mapOf("filename" to "teste.pdf"),"/xray/findings/$id/action" to mapOf("status" to "aberto","note" to "Conferido"))) call(path,"POST",body,token,403)
        }
        call("/xray/runs/$id",expected=404)
        assertEquals("Ano inválido",call("/xray/runs","POST",mapOf("year" to 1999),expected=400)["error"]["message"].asString())
    }
}
