package com.nsp.dashboard.identity.adapter.rest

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
import kotlin.test.assertEquals

/** V23: a conta Assistente só lê Dashboard/relatórios/setores; nenhuma escrita nova. Dados fictícios. */
@SpringBootTest(properties = ["nsp.ai.provider=none"])
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class AssistantReadOnlyAccessTest {
    @Autowired lateinit var mvc: MockMvc
    @Autowired lateinit var mapper: ObjectMapper
    @Autowired lateinit var users: UserRepositoryPort
    @Autowired lateinit var passwords: PasswordHasherPort
    @Autowired lateinit var jdbc: JdbcTemplate
    private lateinit var bot: String
    private lateinit var plain: String
    private val sector = UUID.randomUUID()
    private val period = UUID.randomUUID()

    @BeforeEach fun setup() {
        jdbc.update("DELETE FROM periods"); jdbc.update("DELETE FROM sectors")
        jdbc.update("INSERT INTO sectors(id,name,active,created_at,updated_at) VALUES (?, 'Setor Fictício',true,now(),now())", sector)
        jdbc.update("INSERT INTO periods(id,sector_id,month,year,status,active,created_at,updated_at) VALUES (?,?,1,2030,'OPEN',true,now(),now())", period, sector)
        val password = "senha-ficticia-123"
        fun account(copyFromAssistant: Boolean): String {
            val u = users.save(User.create("Usuário Fictício", "${UUID.randomUUID()}@exemplo.test", passwords.hash(password), Role.COLLABORATOR, null, Instant.now()))
            // Mesmo perfil do Assistente: copia as telas que a V19+V23 deram à conta real (a senha dela não existe aqui).
            if (copyFromAssistant) jdbc.update("""
                INSERT INTO user_screen_access (user_id, screen, allowed)
                SELECT ?::uuid, screen, allowed FROM user_screen_access
                WHERE user_id = (SELECT id FROM users WHERE email = 'assistente.bot@nsp.local')""", u.id.toString())
            return json(call("/auth/login", null, "POST", mapOf("email" to u.email, "password" to password)))["data"]["token"].asString()
        }
        bot = account(true); plain = account(false)
    }

    private fun call(path: String, token: String?, method: String = "GET", body: Any? = null) = run {
        val b = request(HttpMethod.valueOf(method), "/api/v1$path").contextPath("/api/v1")
        token?.let { b.header("Authorization", "Bearer $it") }
        body?.let { b.contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(it)) }
        mvc.perform(b).andReturn()
    }
    private fun json(r: org.springframework.test.web.servlet.MvcResult): JsonNode = mapper.readTree(r.response.contentAsString)
    private fun status(path: String, token: String, method: String = "GET", body: Any? = null) = call(path, token, method, body).response.status

    @Test fun `assistente tem so as telas de leitura mais a distribuicao`() {
        val screens = jdbc.queryForList("""SELECT screen FROM user_screen_access WHERE allowed AND user_id = (SELECT id FROM users WHERE email = 'assistente.bot@nsp.local')""", String::class.java)
        assertEquals(setOf("distribuicao", "dashboard", "serie-historica", "monitoramento-painel-leitura"), screens.toSet())
    }

    @Test fun `assistente le setores dashboard e relatorios`() {
        val q = "sectorId=$sector&year=2030"
        listOf("/sectors", "/reports/dashboard?years=2030&sectorId=$sector", "/reports/historical-series?years=2030",
            "/reports/notifications/total?$q", "/reports/notifications/classification?$q", "/reports/notifications/description?$q",
            "/reports/notifications/professional-category?$q", "/reports/self-notifications?$q",
            "/reports/indicators/compliance?$q", "/reports/indicators/fall-risk?$q", "/reports/indicators/pressure-injury?$q",
            "/periods").forEach { assertEquals(200, status(it, bot), it) }
        // Taxa de crescimento: sem lançamento fictício responde 200 com data nula (desde cf17993); a permissão passa (não é 403).
        assertEquals(200, status("/notifications/growth-rates?$q", bot))
    }

    @Test fun `assistente nao escreve em notificacoes indicadores periodos setores nem usuarios`() {
        val id = UUID.randomUUID()
        val base = mapOf("periodId" to period, "sectorId" to sector)
        val writes = listOf(
            Triple("POST", "/notifications/descriptions", base + mapOf("description" to "Evento Fictício", "descriptionQuantity" to 1)),
            Triple("PATCH", "/notifications/descriptions/$id", mapOf("descriptionQuantity" to 1)),
            Triple("DELETE", "/notifications/descriptions/$id", null),
            Triple("POST", "/notifications/totals", base + mapOf("totalQuantity" to 1)),
            Triple("POST", "/indicators/compliance", base + mapOf("completeWristband" to 1)),
            Triple("PATCH", "/indicators/compliance/$id", mapOf("completeWristband" to 1)),
            Triple("DELETE", "/indicators/compliance/$id", null),
            Triple("POST", "/periods", mapOf("years" to listOf(2031), "sectorIds" to listOf(sector), "startMonth" to 1, "endMonth" to 2)),
            Triple("PATCH", "/periods/$period", mapOf("status" to "CLOSED")),
            Triple("POST", "/sectors", mapOf("name" to "Setor Novo Fictício")),
            Triple("PATCH", "/sectors/$sector", mapOf("name" to "Outro Nome Fictício")),
            Triple("DELETE", "/sectors/$sector", null),
            Triple("POST", "/users", mapOf("name" to "Pessoa Fictícia", "email" to "${UUID.randomUUID()}@exemplo.test", "password" to "senha-ficticia-123", "role" to "ADMIN")),
            Triple("PATCH", "/users/$id", mapOf("name" to "Pessoa Fictícia")),
            Triple("DELETE", "/users/$id", null),
        )
        writes.forEach { (method, path, body) -> assertEquals(403, status(path, bot, method, body), "$method $path") }
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM sectors", Int::class.java))
        assertEquals("OPEN", jdbc.queryForObject("SELECT status FROM periods WHERE id = ?", String::class.java, period))
    }

    @Test fun `colaborador comum continua sem relatorios setores e dashboard`() {
        val q = "sectorId=$sector&year=2030"
        listOf("/sectors", "/reports/dashboard?years=2030", "/reports/notifications/description?$q", "/reports/indicators/compliance?$q")
            .forEach { assertEquals(403, status(it, plain), it) }
    }
}
