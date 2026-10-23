package com.nsp.dashboard.birth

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
class BirthAcceptanceTest {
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
    private fun body() = mapOf("birthDate" to "2026-04-06", "initials" to "F.I.C", "record" to "FIC-123",
        "answers" to mapOf("pulseira" to "SIM","alergia" to "NÃO"),
        "multi" to mapOf("categorias" to listOf("ENFERMEIRA")),"bloodLossMl" to "350,5")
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
        assertTrue("parto-lancamentos" in screens)
        assertFalse("parto-central" in screens)
        val catalog = call("/birth/catalog")["data"]
        assertEquals(80,catalog["meta"].asInt()); assertEquals(5,catalog["moments"].size())
        assertEquals("risk",catalog["moments"][0]["questions"][8]["type"].asString())
        call("/birth/checklists")
        call("/birth/stats",expected = 403)
        call("/birth/stats",token = manager)
        call("/sectors",expected = 403)
    }
    @Test fun `visibilidade por dono 404 alheio e gestor altera preservando origem autor e auditoria`() {
        val r = call("/birth/checklists","POST",body(),expected = 201)["data"]
        val id = r["id"].asString()
        assertTrue(id.matches(Regex("P[0-9a-z]+")))
        assertEquals("sistema",r["origin"].asString()); assertEquals(8.8,r["fill"].asDouble())
        assertEquals("123",r["record"].asString()); assertEquals("NÃO",r["answers"]["alergia"].asString()); assertEquals(350.5,r["bloodLossMl"].asDouble())
        assertEquals(collaboratorId.toString(),r["userId"].asString())
        call("/birth/checklists/$id")
        call("/birth/checklists/$id",token = other,expected = 404)
        assertFalse(call("/birth/checklists",token = other)["data"].any { it["id"].asString() == id })
        val error = call("/birth/checklists/$id","PUT",body(),token = other,expected = 403)
        assertEquals("Só quem lançou ou o gestor altera este checklist",error["error"]["message"].asString())
        // Historical origin survives an authorized update too.
        jdbc.update("UPDATE birth_checklists SET origin='planilha', sheet_row=2 WHERE id=?",id)
        val updated = call("/birth/checklists/$id","PUT",body() + ("collectionDate" to "2026-04-07"),token = manager)["data"]
        assertEquals("planilha",updated["origin"].asString()); assertEquals("2026-04-07",updated["collectionDate"].asString()); assertEquals(r["createdAt"].asString(),updated["createdAt"].asString())
        assertEquals(collaboratorId.toString(),updated["userId"].asString())
        assertEquals("Pessoa Fictícia MANAGER",updated["updatedBy"].asString())
        assertEquals(2,updated["row"].asInt())
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE action='BIRTH_CREATE' AND user_id=?",Int::class.java,collaboratorId))
        val detail = jdbc.queryForObject("SELECT details FROM audit_logs WHERE action='BIRTH_UPDATE' AND resource='Parto Seguro' AND user_id=?",String::class.java,managerId)
        assertEquals("Parto em 06/04/2026 · 3 de 34 itens preenchidos",detail)
    }
    @Test fun `data ausente devolve mensagem exata em 400 e nao cria checklist`() {
        val r = call("/birth/checklists","POST",body() - "birthDate",expected = 400)
        assertEquals("Informe a data do parto",r["error"]["message"].asString())
        val empty = call("/birth/checklists","POST",expected = 400)
        assertEquals("Informe a data do parto",empty["error"]["message"].asString())
        assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM birth_checklists WHERE created_by=?",Int::class.java,collaboratorId))
        assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE action='BIRTH_CREATE' AND user_id=?",Int::class.java,collaboratorId))
        call("/birth/checklists/inexistente",expected = 404)
    }
}
