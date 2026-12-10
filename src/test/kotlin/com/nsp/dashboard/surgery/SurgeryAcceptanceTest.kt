package com.nsp.dashboard.surgery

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
import org.springframework.transaction.annotation.Transactional
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper
import java.time.Instant
import java.util.UUID
import kotlin.test.*

@SpringBootTest(properties = ["nsp.ai.provider=none"])
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
@Transactional
class SurgeryAcceptanceTest {
    @Autowired lateinit var mvc: MockMvc
    @Autowired lateinit var mapper: ObjectMapper
    @Autowired lateinit var users: UserRepositoryPort
    @Autowired lateinit var passwords: PasswordHasherPort
    @Autowired lateinit var jdbc: JdbcTemplate
    private lateinit var manager: String
    private lateinit var collaborator: String
    private lateinit var other: String
    private lateinit var collaboratorId: UUID
    private lateinit var managerId: UUID
    private fun call(path: String, method: String = "GET", body: Any? = null, token: String? = collaborator, expected: Int = 200): JsonNode {
        val b = request(HttpMethod.valueOf(method),"/api/v1$path").contextPath("/api/v1")
        token?.let { b.header("Authorization","Bearer $it") }
        body?.let { b.contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(it)) }
        val r = mvc.perform(b).andReturn().response
        assertEquals(expected,r.status,r.contentAsString)
        return mapper.readTree(r.contentAsString)
    }
    private fun body() = mapOf("sector" to "HH","unit" to " 1b ","procedureDate" to "2026-01-06","initials" to "F.I.C", "record" to "FIC-123",
        "answers" to mapOf("nome" to "SIM","vad" to "NÃO","vad_equip" to "SIM"))
    @BeforeEach fun setup() {
        fun account(role: Role): Pair<UUID,String> {
            val password = "senha-ficticia-123"
            val u = users.save(User.create("Pessoa Fictícia $role","${UUID.randomUUID()}@exemplo.test",passwords.hash(password),role,null,Instant.now()))
            val response = call("/auth/login","POST",mapOf("email" to u.email,"password" to password),token = null)
            return u.id to response["data"]["token"].asString()
        }
        account(Role.MANAGER).also { managerId = it.first; manager = it.second }
        account(Role.COLLABORATOR).also { collaboratorId = it.first; collaborator = it.second }
        other = account(Role.COLLABORATOR).second
    }
    @Test fun `colaboradora alcanca catalogo e checklists mas central retorna 403 pelo filtro real`() {
        val screens = call("/access/me")["data"]["screens"].toList().map { it.asString() }
        assertTrue("cirurgia-lancamentos" in screens)
        assertFalse("cirurgia-central" in screens)
        val catalog = call("/surgery/catalog")["data"]
        assertEquals(80,catalog["meta"].asInt()); assertEquals(4,catalog["moments"].size())
        assertEquals("SIM",catalog["moments"][0]["questions"][16]["when"]["value"].asString())
        call("/surgery/checklists")
        call("/surgery/stats",expected = 403)
        call("/surgery/stats",token = manager)
    }
    @Test fun `visibilidade por dono 404 alheio e gestor altera preservando origem autor e auditoria`() {
        val r = call("/surgery/checklists","POST",body(),expected = 201)["data"]
        val id = r["id"].asString()
        assertTrue(id.matches(Regex("C[0-9a-z]+")))
        assertEquals("sistema",r["origin"].asString()); assertEquals("1B",r["unit"].asString())
        assertEquals("123",r["record"].asString()); assertEquals("NÃO SE APLICA",r["answers"]["vad_equip"].asString())
        assertEquals(collaboratorId.toString(),r["userId"].asString())
        call("/surgery/checklists/$id")
        call("/surgery/checklists/$id",token = other,expected = 404)
        assertFalse(call("/surgery/checklists",token = other)["data"].any { it["id"].asString() == id })
        val error = call("/surgery/checklists/$id","PUT",body(),token = other,expected = 403)
        assertEquals("Só quem lançou ou o gestor altera este checklist",error["error"]["message"].asString())
        // Historical origin survives an authorized update too.
        jdbc.update("UPDATE surgery_checklists SET origin='planilha', sheet='FICTICIA', sheet_row=2 WHERE id=?",id)
        val updated = call("/surgery/checklists/$id","PUT",body() + ("unit" to "1C"),token = manager)["data"]
        assertEquals("planilha",updated["origin"].asString()); assertEquals("1C",updated["unit"].asString())
        assertEquals(collaboratorId.toString(),updated["userId"].asString())
        assertEquals("Pessoa Fictícia MANAGER",updated["updatedBy"].asString())
        assertEquals("FICTICIA",updated["sheet"].asString()); assertEquals(2,updated["row"].asInt())
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE action='SURGERY_CREATE' AND user_id=?",Int::class.java,collaboratorId))
        val detail = jdbc.queryForObject("SELECT details FROM audit_logs WHERE action='SURGERY_UPDATE' AND details LIKE 'Hospital do Homem · 1C%' AND user_id=?",String::class.java,managerId)
        assertEquals("Hospital do Homem · 1C · Sign in: parcial, Time out: pendente, Sign out: pendente, Assinaturas: pendente",detail)
    }
    @Test fun `apagar um checklist so o administrador, com copia, auditoria, 404 e mes fechado recusado`() {
        val password = "senha-ficticia-123"
        val adminUser = users.save(User.create("Admin Fictício","${UUID.randomUUID()}@exemplo.test",passwords.hash(password),Role.ADMIN,null,Instant.now()))
        val admin = call("/auth/login","POST",mapOf("email" to adminUser.email,"password" to password),token = null)["data"]["token"].asString()
        val id = call("/surgery/checklists","POST",body(),expected = 201)["data"]["id"].asString()
        val other = call("/surgery/checklists","POST",body() + ("procedureDate" to "2026-02-10"),expected = 201)["data"]["id"].asString()
        call("/surgery/checklists/$id","DELETE",token = collaborator,expected = 403)
        call("/surgery/checklists/$id","DELETE",token = manager,expected = 403)
        call("/surgery/checklists/inexistente","DELETE",token = admin,expected = 404)
        call("/surgery/checklists/$id")
        val done = call("/surgery/checklists/$id","DELETE",token = admin)["data"]
        assertEquals(id,done["id"].asString()); assertEquals("2026-01",done["competence"].asString()); assertEquals("HH",done["sector"].asString())
        call("/surgery/checklists/$id",expected = 404)
        // Mês fechado do setor: recusa e o checklist continua (fevereiro: o período de janeiro o JPA já leu, e não enxerga o UPDATE por JDBC).
        val sectorId = jdbc.queryForList("SELECT id FROM sectors WHERE upper(name)='HOSPITAL DO HOMEM'",UUID::class.java).firstOrNull()
            ?: UUID.randomUUID().also { jdbc.update("INSERT INTO sectors(id,name,active,created_at,updated_at) VALUES (?,'HOSPITAL DO HOMEM',true,now(),now())",it) }
        val closed = jdbc.update("UPDATE periods SET status='CLOSED' WHERE sector_id=? AND month=2 AND year=2026",sectorId)
        if (closed == 0) jdbc.update("INSERT INTO periods(id,sector_id,month,year,status,active,created_at,updated_at) VALUES (?,?,2,2026,'CLOSED',true,now(),now())",UUID.randomUUID(),sectorId)
        assertEquals("PERIOD_CLOSED",call("/surgery/checklists/$other","DELETE",token = admin,expected = 409)["error"]["code"].asString())
        call("/surgery/checklists/$other")
        val copy = jdbc.queryForMap("SELECT deleted_count,competence,sector,records->0->>'id' AS rid FROM surgery_month_deletions WHERE id=?",UUID.fromString(done["backupId"].asString()))
        assertEquals(listOf(1,"2026-01","HH",id),listOf(copy["deleted_count"],copy["competence"].toString().trim(),copy["sector"],copy["rid"]))
        val details = jdbc.queryForObject("SELECT details FROM audit_logs WHERE action='DELETE' AND user_id=? ORDER BY created_at DESC LIMIT 1",String::class.java,adminUser.id)!!
        assertTrue(details.startsWith("Apagou o checklist $id (2026-01, Hospital do Homem)"))
        assertFalse(details.contains("F.I.C") || details.contains("123"))
    }
    @Test fun `setor ausente devolve mensagem exata em 400 e nao cria checklist`() {
        val r = call("/surgery/checklists","POST",body() - "sector",expected = 400)
        assertEquals("Escolha o setor: Hospital do Homem ou Centro Cirúrgico",r["error"]["message"].asString())
        call("/surgery/checklists/inexistente",expected = 404)
    }
}
