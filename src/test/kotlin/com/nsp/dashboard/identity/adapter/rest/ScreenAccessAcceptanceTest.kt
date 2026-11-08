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
import kotlin.test.*

@SpringBootTest(properties = ["nsp.ai.provider=none"])
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class ScreenAccessAcceptanceTest {
    @Autowired lateinit var mvc: MockMvc
    @Autowired lateinit var mapper: ObjectMapper
    @Autowired lateinit var users: UserRepositoryPort
    @Autowired lateinit var passwords: PasswordHasherPort
    @Autowired lateinit var jdbc: JdbcTemplate
    private lateinit var admin: String
    private lateinit var manager: String
    private lateinit var collaborator: String
    private lateinit var managerId: UUID
    private lateinit var collaboratorId: UUID
    private fun call(path: String, method: String = "GET", body: Any? = null, token: String? = admin, expected: Int = 200): JsonNode {
        val b = request(HttpMethod.valueOf(method), "/api/v1$path").contextPath("/api/v1")
        token?.let { b.header("Authorization", "Bearer $it") }
        body?.let { b.contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(it)) }
        val response = mvc.perform(b).andReturn().response
        assertEquals(expected, response.status, response.contentAsString)
        return mapper.readTree(response.contentAsString)
    }
    @BeforeEach fun setup() {
        fun account(role: Role): Pair<UUID, String> {
            val password = "senha-ficticia-123"
            val u = users.save(User.create("Pessoa Fictícia", "${UUID.randomUUID()}@exemplo.test", passwords.hash(password), role, null, Instant.now()))
            val login = call("/auth/login", "POST", mapOf("email" to u.email, "password" to password), token = null)
            return u.id to login["data"]["token"].asString()
        }
        admin = account(Role.ADMIN).second
        account(Role.MANAGER).also { managerId = it.first; manager = it.second }
        account(Role.COLLABORATOR).also { collaboratorId = it.first; collaborator = it.second }
    }
    @Test fun `gestor recebe raio x imediatamente e bloqueio dashboard nao afeta painel nem serie`() {
        call("/xray/runs", token = manager, expected = 403)
        call("/access/users/$managerId/screens/raio-x", "PUT", mapOf("allowed" to true))
        call("/xray/runs", token = manager)
        call("/access/users/$managerId/screens/dashboard", "PUT", mapOf("allowed" to false))
        call("/reports/dashboard?years=2030", token = manager, expected = 403)
        call("/reports/historical-series?years=2030", token = manager)
        call("/monitoring/panel?competence=2030-01", token = manager)
        val me = call("/access/me", token = manager)["data"]["screens"].toList().map { it.asString() }.toSet()
        assertFalse("dashboard" in me); assertTrue("raio-x" in me)
        assertEquals(me, call("/users/me", token = manager)["data"]["screens"].toList().map { it.asString() }.toSet())
        call("/access/users/$managerId/screens/dashboard", "PUT", mapOf("allowed" to null))
        call("/reports/dashboard?years=2030", token = manager)
        assertEquals(3, jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE resource='UserScreenAccess' AND details LIKE ?", Int::class.java, "%$managerId%"))
    }
    @Test fun `painel tem bloqueio proprio e distribuicao pode ser liberada`() {
        call("/access/users/$managerId/screens/monitoramento-painel", "PUT", mapOf("allowed" to false))
        call("/monitoring/panel?competence=2030-01", token = manager, expected = 403)
        call("/access/users/$managerId/screens/monitoramento-painel", "PUT", mapOf("allowed" to null))
        call("/monitoring/panel?competence=2030-01", token = manager)
        // A Central do monitoramento saiu (repetia o Painel): a tela não existe mais.
        call("/access/users/$managerId/screens/central", "PUT", mapOf("allowed" to true), expected = 400)
        call("/monitoring/central?competence=2030-01", token = manager, expected = 404)
        call("/monitoring/distribution?competence=2030-01", token = manager, expected = 403)
        call("/access/users/$managerId/screens/distribuicao", "PUT", mapOf("allowed" to true))
        call("/monitoring/distribution?competence=2030-01", token = manager)
        call("/access/users/$collaboratorId/screens/raio-x", "PUT", mapOf("allowed" to true))
        call("/xray/runs", token = collaborator)
        call("/access/users/$collaboratorId/screens/raio-x", "PUT", mapOf("allowed" to false))
        call("/xray/runs", token = collaborator, expected = 403)
    }
    @Test fun `leituras administrativas e escritas sao so admin`() {
        for (token in listOf(manager, collaborator)) {
            for (path in listOf("/access/screens", "/access/roles", "/access/users/$managerId")) call(path, token = token, expected = 403)
            call("/access/users/$managerId/screens/dashboard", "PUT", mapOf("allowed" to true), token, 403)
            call("/access/roles/MANAGER/screens/dashboard", "PUT", mapOf("allowed" to true), token, 403)
            call("/access/me", token = token)
        }
        call("/access/me", token = null, expected = 401)
        call("/access/roles/ADMIN/screens/dashboard", "PUT", mapOf("allowed" to false), expected = 400)
        call("/access/roles/MANAGER/screens/usuarios", "PUT", mapOf("allowed" to true), expected = 400)
        call("/access/roles/MANAGER/screens/acessos", "PUT", mapOf("allowed" to true), expected = 400)
        call("/access/users/$managerId/screens/inexistente", "PUT", mapOf("allowed" to true), expected = 400)
        call("/access/users/${UUID.randomUUID()}", expected = 404)
    }
    @Test fun `V10 reproduz telas do menu atual e colaborador tem quatro autoridades`() {
        val expectedManager = setOf("dashboard", "serie-historica", "cadastros", "indicadores", "notificacoes", "changelog", "carregar-planilha", "monitoramento-painel", "campos-metas", "cirurgia-central", "cirurgia-lancamentos", "parto-central", "parto-lancamentos")
        assertEquals(expectedManager, call("/access/me", token = manager)["data"]["screens"].toList().map { it.asString() }.toSet())
        assertEquals(setOf("meu-monitoramento", "cirurgia-lancamentos", "parto-lancamentos"), call("/access/me", token = collaborator)["data"]["screens"].toList().map { it.asString() }.toSet())
        assertEquals(ScreenCatalog.screens.map { it.key }.toSet(), call("/access/me")["data"]["screens"].toList().map { it.asString() }.toSet())
        call("/reports/dashboard?years=2030", token = manager)
        call("/monitoring/panel?competence=2030-01", token = manager)
        call("/xray/runs", token = manager, expected = 403)
        call("/monitoring/distribution?competence=2030-01", token = manager, expected = 403)
        call("/reports/dashboard?years=2030", token = collaborator, expected = 403)
        // A tela da Cirurgia Segura abre só /surgery/** para o colaborador.
        call("/surgery/checklists", token = collaborator)
        call("/reports/dashboard", token = collaborator, expected = 403)
    }
    private fun upload(path: String, token: String): Int {
        val file = org.springframework.mock.web.MockMultipartFile("file", "nao-e-planilha.txt", "text/plain", "x".toByteArray())
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart("/api/v1$path").file(file)
            .contextPath("/api/v1").header("Authorization", "Bearer $token")).andReturn().response.status
    }
    @Test fun `assistente so com distribuicao carrega planilha da cirurgia mas nao ve o resto da cirurgia`() {
        for (screen in listOf("meu-monitoramento", "cirurgia-lancamentos", "parto-lancamentos"))
            call("/access/users/$collaboratorId/screens/$screen", "PUT", mapOf("allowed" to false))
        call("/access/users/$collaboratorId/screens/distribuicao", "PUT", mapOf("allowed" to true))
        // Passa da barreira de segurança (400 = arquivo inválido, validado dentro do controller); nunca 403.
        for (path in listOf("/surgery/import/preview", "/surgery/import/check", "/surgery/import")) assertEquals(400, upload(path, collaborator), path)
        call("/surgery/checklists", token = collaborator, expected = 403)
        call("/surgery/checklists", "POST", emptyMap<String, Any>(), collaborator, 403)
    }
    @Test fun `assistente so com distribuicao carrega planilha do parto mas nao ve o resto do parto`() {
        for (screen in listOf("meu-monitoramento", "cirurgia-lancamentos", "parto-lancamentos"))
            call("/access/users/$collaboratorId/screens/$screen", "PUT", mapOf("allowed" to false))
        call("/access/users/$collaboratorId/screens/distribuicao", "PUT", mapOf("allowed" to true))
        for (path in listOf("/birth/import/preview", "/birth/import/check", "/birth/import")) assertEquals(400, upload(path, collaborator), path)
        call("/birth/checklists", token = collaborator, expected = 403)
    }
    @Test fun `colaborador sem permissao de planilha recebe 403 no carregar planilha do parto`() {
        for (path in listOf("/birth/import/preview", "/birth/import/check", "/birth/import")) assertEquals(403, upload(path, collaborator), path)
    }
    @Test fun `colaborador sem permissao de planilha recebe 403 no carregar planilha`() {
        // Tem a tela da Cirurgia Segura (lançamentos), mas não SURGERY_CENTRAL_VIEW nem MONITORING_DISTRIBUTION_MANAGE.
        for (path in listOf("/surgery/import/preview", "/surgery/import/check", "/surgery/import")) assertEquals(403, upload(path, collaborator), path)
        call("/access/users/$collaboratorId/screens/cirurgia-lancamentos", "PUT", mapOf("allowed" to false))
        for (path in listOf("/surgery/import/preview", "/surgery/import/check", "/surgery/import")) assertEquals(403, upload(path, collaborator), path)
    }
    @Test fun `ajuste falso e nulo persistem corretamente e excluir usuario cascateia`() {
        call("/access/users/$managerId/screens/raio-x", "PUT", mapOf("allowed" to false))
        val rows = call("/access/users/$managerId")["data"]
        val xray = rows.first { it["screen"].asString() == "raio-x" }
        assertFalse(xray["inherited"].asBoolean()); assertFalse(xray["override"].asBoolean()); assertFalse(xray["effective"].asBoolean())
        call("/access/users/$managerId/screens/raio-x", "PUT", mapOf("allowed" to null))
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM user_screen_access WHERE user_id=?", Int::class.java, managerId))
        call("/access/users/$managerId/screens/raio-x", "PUT", mapOf("allowed" to true))
        jdbc.update("DELETE FROM refresh_tokens WHERE user_id=?", managerId)
        jdbc.update("DELETE FROM users WHERE id=?", managerId)
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM user_screen_access WHERE user_id=?", Int::class.java, managerId))
    }
}
