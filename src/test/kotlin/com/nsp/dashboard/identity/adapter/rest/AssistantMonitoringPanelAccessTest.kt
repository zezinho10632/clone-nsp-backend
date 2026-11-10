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
import kotlin.test.assertTrue

/** V31: a conta Assistente lê o Painel do Monitoramento (todas as unidades) e continua sem escrever nele. Dados fictícios. */
@SpringBootTest(properties = ["nsp.ai.provider=none"])
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class AssistantMonitoringPanelAccessTest {
    @Autowired lateinit var mvc: MockMvc
    @Autowired lateinit var mapper: ObjectMapper
    @Autowired lateinit var users: UserRepositoryPort
    @Autowired lateinit var passwords: PasswordHasherPort
    @Autowired lateinit var jdbc: JdbcTemplate
    private val password = "senha-ficticia-123"
    private val competence = "2030-01"
    private val sector = UUID.randomUUID()
    private val period = UUID.randomUUID()
    private lateinit var bot: String
    private lateinit var admin: String
    private lateinit var plain: String

    @BeforeEach fun setup() {
        jdbc.update("DELETE FROM periods"); jdbc.update("DELETE FROM sectors")
        jdbc.update("INSERT INTO sectors(id,name,active,created_at,updated_at) VALUES (?, 'Setor Fictício',true,now(),now())", sector)
        jdbc.update("INSERT INTO periods(id,sector_id,month,year,status,active,created_at,updated_at) VALUES (?,?,1,2030,'OPEN',true,now(),now())", period, sector)
        fun account(role: Role, copyFromAssistant: Boolean = false): Pair<UUID, String> {
            val u = users.save(User.create("Usuário Fictício", "${UUID.randomUUID()}@exemplo.test", passwords.hash(password), role, null, Instant.now()))
            // Mesmo perfil do Assistente: copia as telas que a V19+V23+V31 deram à conta real (a senha dela não existe aqui).
            if (copyFromAssistant) jdbc.update("""
                INSERT INTO user_screen_access (user_id, screen, allowed)
                SELECT ?::uuid, screen, allowed FROM user_screen_access
                WHERE user_id = (SELECT id FROM users WHERE email = 'assistente.bot@nsp.local')""", u.id.toString())
            return u.id to json(call("/auth/login", null, "POST", mapOf("email" to u.email, "password" to password)))["data"]["token"].asString()
        }
        bot = account(Role.COLLABORATOR, true).second; admin = account(Role.ADMIN).second
        val (otherId, other) = account(Role.COLLABORATOR); plain = other
        // A unidade é distribuída a OUTRA pessoa: o Assistente não é responsável por ela.
        assertEquals(200, status("/monitoring/distribution", admin, "PUT", mapOf("competence" to competence, "sectorId" to sector, "collaboratorId" to otherId)))
    }

    private fun call(path: String, token: String?, method: String = "GET", body: Any? = null) = run {
        val b = request(HttpMethod.valueOf(method), "/api/v1$path").contextPath("/api/v1")
        token?.let { b.header("Authorization", "Bearer $it") }
        body?.let { b.contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(it)) }
        mvc.perform(b).andReturn()
    }
    private fun json(r: org.springframework.test.web.servlet.MvcResult): JsonNode = mapper.readTree(r.response.contentAsString)
    private fun status(path: String, token: String, method: String = "GET", body: Any? = null) = call(path, token, method, body).response.status

    @Test fun `assistente tem a tela so de leitura do painel e nao a tela completa`() {
        val screens = jdbc.queryForList("""SELECT screen FROM user_screen_access WHERE allowed AND user_id = (SELECT id FROM users WHERE email = 'assistente.bot@nsp.local')""", String::class.java).toSet()
        assertTrue("monitoramento-painel-leitura" in screens)
        assertTrue("monitoramento-painel" !in screens && "campos-metas" !in screens && "meu-monitoramento" !in screens)
        assertEquals(setOf("MONITORING_PANEL_VIEW"), ScreenCatalog.require("monitoramento-painel-leitura").permissions)
    }

    @Test fun `assistente le o painel de todas as unidades e de uma unidade`() {
        val all = call("/monitoring/panel?competence=$competence", bot)
        assertEquals(200, all.response.status)
        assertEquals(1, json(all)["data"]["units"].size(), "o Assistente vê a unidade mesmo sem ser o responsável")
        assertEquals(200, status("/monitoring/panel?competence=$competence&sectorId=$sector", bot))
    }

    @Test fun `assistente nao escreve no monitoramento`() {
        val id = UUID.randomUUID()
        val unit = mapOf("competence" to competence, "sectorId" to sector)
        listOf(
            Triple("PUT", "/monitoring/entries/$id", unit + mapOf("kind" to "patient", "name" to "AB", "record" to "123")),
            Triple("DELETE", "/monitoring/entries/$id", null),
            Triple("POST", "/monitoring/send", unit),
            Triple("POST", "/monitoring/approve", unit),
            Triple("PUT", "/monitoring/indicator-choice", unit + mapOf("meta" to "01", "questionKey" to "pulseira")),
            Triple("PUT", "/monitoring/fields", mapOf("version" to 1, "metas" to emptyMap<String, Any>())),
        ).forEach { (method, path, body) -> assertEquals(403, status(path, bot, method, body), "$method $path") }
    }

    @Test fun `demais contas ficam como antes`() {
        assertEquals(403, status("/monitoring/panel?competence=$competence", plain))
        assertEquals(200, status("/monitoring/panel?competence=$competence", admin))
    }
}
