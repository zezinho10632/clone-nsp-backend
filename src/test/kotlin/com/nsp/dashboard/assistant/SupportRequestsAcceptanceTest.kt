package com.nsp.dashboard.assistant

import com.nsp.dashboard.TestcontainersConfiguration
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.domain.User
import com.nsp.dashboard.identity.usecase.port.PasswordHasherPort
import com.nsp.dashboard.identity.usecase.port.UserRepositoryPort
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
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Rotas de "Pedidos ao NSP" (V38) com banco real e contas fictícias. */
@SpringBootTest(properties = ["nsp.ai.provider=none", "nsp.assistant.provider=none"])
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class SupportRequestsAcceptanceTest {
    @Autowired lateinit var mvc: MockMvc
    @Autowired lateinit var mapper: ObjectMapper
    @Autowired lateinit var users: UserRepositoryPort
    @Autowired lateinit var passwords: PasswordHasherPort
    @Autowired lateinit var jdbc: JdbcTemplate
    private lateinit var admin: String
    private lateinit var person: String

    @BeforeEach fun setup() {
        jdbc.update("DELETE FROM assistant_support_requests")
        fun account(role: Role): String {
            val user = users.save(User.create("Conta Fictícia", "${UUID.randomUUID()}@exemplo.test", passwords.hash("senha-ficticia-123"), role, null, Instant.now()))
            return json(call("/auth/login", null, "POST", mapOf("email" to user.email, "password" to "senha-ficticia-123")))["data"]["token"].asString()
        }
        admin = account(Role.ADMIN); person = account(Role.COLLABORATOR)
    }

    private fun call(path: String, token: String?, method: String = "GET", body: Any? = null): MvcResult {
        val b = request(HttpMethod.valueOf(method), "/api/v1$path").contextPath("/api/v1")
        token?.let { b.header("Authorization", "Bearer $it") }
        body?.let { b.contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(it)) }
        return mvc.perform(b).andReturn()
    }
    private fun json(r: MvcResult): JsonNode = mapper.readTree(r.response.contentAsString)

    @Test fun `pessoa manda, so o admin lista e resolve, e tudo vai para a auditoria`() {
        val sent = call("/assistant/support-requests", person, "POST", mapOf("message" to "Quero uma coluna nova", "screen" to "Painel do monitoramento",
            "conversation" to listOf(mapOf("role" to "user", "text" to "oi"), mapOf("role" to "assistant", "text" to "não sei"))))
        assertEquals(201, sent.response.status)
        val id = json(sent)["data"]["id"].asString()
        assertEquals(403, call("/assistant/support-requests", person).response.status)
        assertEquals(403, call("/assistant/support-requests/$id/resolve", person, "POST").response.status)
        val open = json(call("/assistant/support-requests?status=OPEN", admin))["data"]
        assertEquals(1, open.size()); assertEquals("Painel do monitoramento", open[0]["screen"].asString()); assertEquals("Pessoa: oi\nAssistente: não sei", open[0]["conversation"].asString())
        assertEquals(200, call("/assistant/support-requests/$id/resolve", admin, "POST").response.status)
        assertEquals(0, json(call("/assistant/support-requests?status=OPEN", admin))["data"].size())
        assertEquals(1, json(call("/assistant/support-requests?status=RESOLVED", admin))["data"].size())
        assertEquals(400, call("/assistant/support-requests/$id/resolve", admin, "POST").response.status)
        assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE resource = 'Pedidos ao NSP'", Int::class.java))
    }

    @Test fun `pedido sem texto e recusado e sem login nao entra`() {
        assertEquals(400, call("/assistant/support-requests", person, "POST", mapOf("message" to "  ")).response.status)
        assertTrue(call("/assistant/support-requests", null, "POST", mapOf("message" to "oi")).response.status in listOf(401, 403))
    }

    @Test fun `com a IA desligada a resposta oferece mandar o pedido ao NSP`() {
        val answer = json(call("/assistant/ask", person, "POST", mapOf("question" to "como faço isso?")))["data"]
        assertEquals("DISABLED", answer["status"].asString()); assertTrue(answer["canSendToNsp"].asBoolean())
    }
}

/** Chave desligada: o envio é recusado e o chat não oferece o botão. */
@SpringBootTest(properties = ["nsp.ai.provider=none", "nsp.assistant.provider=none", "nsp.assistant.support-requests.enabled=false"])
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class SupportRequestsDisabledTest {
    @Autowired lateinit var mvc: MockMvc
    @Autowired lateinit var mapper: ObjectMapper
    @Autowired lateinit var users: UserRepositoryPort
    @Autowired lateinit var passwords: PasswordHasherPort

    @Test fun `desligado nao grava e nao oferece o botao`() {
        val user = users.save(User.create("Conta Fictícia", "${UUID.randomUUID()}@exemplo.test", passwords.hash("senha-ficticia-123"), Role.COLLABORATOR, null, Instant.now()))
        fun call(path: String, body: Any, token: String? = null) = mvc.perform(request(HttpMethod.POST, "/api/v1$path").contextPath("/api/v1").contentType(MediaType.APPLICATION_JSON)
            .content(mapper.writeValueAsString(body)).also { b -> token?.let { b.header("Authorization", "Bearer $it") } }).andReturn()
        val token = mapper.readTree(call("/auth/login", mapOf("email" to user.email, "password" to "senha-ficticia-123")).response.contentAsString)["data"]["token"].asString()
        assertEquals(400, call("/assistant/support-requests", mapOf("message" to "oi"), token).response.status)
        assertTrue(!mapper.readTree(call("/assistant/ask", mapOf("question" to "oi?"), token).response.contentAsString)["data"]["canSendToNsp"].asBoolean())
    }
}
