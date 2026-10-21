package com.nsp.dashboard.identity.adapter.rest

import com.nsp.dashboard.identity.domain.*
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.authorization.AuthenticatedUser
import com.nsp.dashboard.identity.usecase.command.*
import com.nsp.dashboard.identity.usecase.query.*
import com.nsp.dashboard.shared.web.GlobalExceptionHandler
import io.mockk.*
import org.junit.jupiter.api.Test
import org.springframework.context.annotation.*
import org.springframework.http.MediaType
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import java.util.UUID
import kotlin.test.*

class ScreenAccessRestContractTest {
    @Test fun `contrato distingue null explicito de propriedade ausente`() {
        val mapper = tools.jackson.module.kotlin.jacksonObjectMapper()
        val type = com.nsp.dashboard.identity.adapter.rest.request.SetUserScreenAccessRequest::class.java
        assertNull(mapper.readValue("{\"allowed\":null}", type).allowed)
        assertFalse(mapper.readValue("{\"allowed\":false}", type).allowed!!)
        assertFails { mapper.readValue("{}", type) }
        val roleType = com.nsp.dashboard.identity.adapter.rest.request.SetRoleScreenAccessRequest::class.java
        assertFails { mapper.readValue("{}", roleType) }
        assertFails { mapper.readValue("{\"allowed\":null}", roleType) }
    }

    @Test fun `importacao mantem CREATE compartilhado mas nao abre endpoint exclusivo de indicadores`() {
        AnnotationConfigApplicationContext(ScreenAccessRestTestConfiguration::class.java).use { context ->
            val controller = context.getBean(com.nsp.dashboard.indicators.adapter.rest.ComplianceIndicatorController::class.java)
            val creator = context.getBean(com.nsp.dashboard.indicators.usecase.command.CreateIndicatorUseCase::class.java)
            val period = UUID.randomUUID(); val sector = UUID.randomUUID()
            every { creator.execute(any(), any()) } returns com.nsp.dashboard.indicators.domain.IndicatorRecords.create(
                com.nsp.dashboard.indicators.domain.IndicatorKind.COMPLIANCE, period, sector, emptyMap(), null, java.time.Instant.now(), requireAll = false)
            val mvc = MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(GlobalExceptionHandler()).build()
            try {
                for ((screens, expected) in listOf(setOf("carregar-planilha") to 403, setOf("carregar-planilha", "indicadores") to 201)) {
                    val effective = com.nsp.dashboard.identity.domain.policy.ScreenAccessPolicy.permissions(Role.MANAGER, emptySet(), emptyMap(), screens.associateWith { true })
                    assertTrue("COMPLIANCE_INDICATOR_CREATE" in effective)
                    val principal = AuthenticatedUser(UUID.randomUUID(), "pessoa@exemplo.test", "Pessoa Fictícia", Role.MANAGER, effective, screens)
                    SecurityContextHolder.getContext().authentication = UsernamePasswordAuthenticationToken(principal, null,
                        effective.map { org.springframework.security.core.authority.SimpleGrantedAuthority(it) })
                    val body = "{\"periodId\":\"$period\",\"sectorId\":\"$sector\"}"
                    assertEquals(expected, mvc.perform(post("/indicators/compliance").contentType(MediaType.APPLICATION_JSON).content(body)).andReturn().response.status)
                }
                verify(exactly = 1) { creator.execute(any(), any()) }
            } finally { SecurityContextHolder.clearContext() }
        }
    }

    @Test fun `admin le e escreve gestor e colaborador recebem 403 e me e publico para autenticados`() {
        AnnotationConfigApplicationContext(ScreenAccessRestTestConfiguration::class.java).use { context ->
            val catalog = context.getBean(ListAccessScreensQuery::class.java)
            val roles = context.getBean(GetRoleScreenAccessQuery::class.java)
            val users = context.getBean(GetUserScreenAccessQuery::class.java)
            val me = context.getBean(GetMyScreenAccessQuery::class.java)
            val setRole = context.getBean(SetRoleScreenAccessUseCase::class.java)
            val setUser = context.getBean(SetUserScreenAccessUseCase::class.java)
            every { catalog.execute() } returns ScreenCatalog.screens
            every { roles.execute() } returns emptyList()
            every { users.execute(any()) } returns emptyList()
            every { me.execute() } returns setOf("dashboard")
            every { setRole.execute(any(), any(), any()) } just Runs
            every { setUser.execute(any(), any(), any()) } just Runs
            val mvc = MockMvcBuilders.standaloneSetup(context.getBean(ScreenAccessController::class.java))
                .setControllerAdvice(GlobalExceptionHandler()).build()
            val userId = UUID.randomUUID()
            try {
                for (role in Role.entries) {
                    val principal = AuthenticatedUser(UUID.randomUUID(), "pessoa@exemplo.test", "Pessoa Fictícia", role, setOf("ACCESS_MANAGE"))
                    SecurityContextHolder.getContext().authentication = UsernamePasswordAuthenticationToken(principal, null, emptyList())
                    val status = if (role == Role.ADMIN) 200 else 403
                    for (path in listOf("/access/screens", "/access/roles", "/access/users/$userId"))
                        assertEquals(status, mvc.perform(get(path)).andReturn().response.status, path)
                    for (path in listOf("/access/roles/MANAGER/screens/dashboard", "/access/users/$userId/screens/dashboard"))
                        assertEquals(status, mvc.perform(put(path).contentType(MediaType.APPLICATION_JSON).content("{\"allowed\":true}")).andReturn().response.status, path)
                    assertEquals(200, mvc.perform(get("/access/me")).andReturn().response.status)
                }
                verify(exactly = 1) { setRole.execute(Role.MANAGER, "dashboard", true) }
                verify(exactly = 1) { setUser.execute(userId, "dashboard", true) }
                verify(exactly = 1) { catalog.execute() }
            } finally { SecurityContextHolder.clearContext() }
        }
    }
}

/** @TestConfiguration: registrada só por este teste, fora da varredura dos testes @SpringBootTest. */
@org.springframework.boot.test.context.TestConfiguration(proxyBeanMethods = false)
@EnableMethodSecurity
class ScreenAccessRestTestConfiguration {
    @Bean fun templates() = org.springframework.security.core.annotation.AnnotationTemplateExpressionDefaults()
    @Bean fun indicatorCreator() = mockk<com.nsp.dashboard.indicators.usecase.command.CreateIndicatorUseCase>()
    @Bean fun indicatorController(creator: com.nsp.dashboard.indicators.usecase.command.CreateIndicatorUseCase) =
        com.nsp.dashboard.indicators.adapter.rest.ComplianceIndicatorController(creator, mockk(), mockk(), mockk(), mockk())

    @Bean fun catalog() = mockk<ListAccessScreensQuery>()
    @Bean fun roles() = mockk<GetRoleScreenAccessQuery>()
    @Bean fun users() = mockk<GetUserScreenAccessQuery>()
    @Bean fun me() = mockk<GetMyScreenAccessQuery>()
    @Bean fun setRole() = mockk<SetRoleScreenAccessUseCase>()
    @Bean fun setUser() = mockk<SetUserScreenAccessUseCase>()
    @Bean fun controller(catalog: ListAccessScreensQuery, roles: GetRoleScreenAccessQuery, users: GetUserScreenAccessQuery,
        me: GetMyScreenAccessQuery, setRole: SetRoleScreenAccessUseCase, setUser: SetUserScreenAccessUseCase) =
        ScreenAccessController(catalog, roles, users, me, setRole, setUser)
}
