package com.nsp.dashboard.xray

import com.nsp.dashboard.shared.security.RequiresPermission
import com.nsp.dashboard.shared.web.GlobalExceptionHandler
import com.nsp.dashboard.xray.adapter.rest.*
import com.nsp.dashboard.xray.domain.*
import com.nsp.dashboard.xray.usecase.command.*
import com.nsp.dashboard.xray.usecase.query.*
import io.mockk.*
import org.junit.jupiter.api.Test
import org.springframework.context.annotation.*
import org.springframework.http.MediaType
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity
import org.springframework.security.core.annotation.AnnotationTemplateExpressionDefaults
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import tools.jackson.module.kotlin.jacksonObjectMapper
import java.util.UUID
import kotlin.test.*

class XrayRestContractTest {
    private val mapper=jacksonObjectMapper()
    @Test fun `admin acessa endpoints e gestor colaborador recebem 403 antes de consultar`() {
        AnnotationConfigApplicationContext(XrayRestTestConfiguration::class.java).use { context ->
            val list=context.getBean(ListXrayRunsQuery::class.java)
            every { list.execute() } returns emptyList()
            val get=context.getBean(GetXrayRunQuery::class.java)
            every { get.execute(any()) } throws XrayMissing("Execução não encontrada")
            val history=context.getBean(ListXrayHistoryQuery::class.java)
            every { history.execute(any()) } returns emptyList()
            val mvc=MockMvcBuilders.standaloneSetup(context.getBean(XrayController::class.java)).setControllerAdvice(XrayExceptionHandler(),GlobalExceptionHandler()).build()
            fun authenticate(authorities: List<String>) {
                SecurityContextHolder.getContext().authentication=UsernamePasswordAuthenticationToken("ficticio","",authorities.map(::SimpleGrantedAuthority))
            }
            try {
                authenticate(listOf("AUDIT_LOG_VIEW","XRAY_MANAGE"))
                assertEquals(200,mvc.perform(get("/xray/runs")).andReturn().response.status)
                assertEquals(200,mvc.perform(get("/xray/history?kind=tratamento")).andReturn().response.status)
                assertEquals(404,mvc.perform(get("/xray/runs/${UUID.randomUUID()}")).andReturn().response.status)
                for(role in listOf("MANAGER","COLLABORATOR")) {
                    authenticate(listOf("ROLE_$role","REPORT_VIEW"))
                    val id=UUID.randomUUID()
                    for(path in listOf("/xray/runs","/xray/runs/$id","/xray/findings/$id","/xray/history"))
                        assertEquals(403,mvc.perform(get(path)).andReturn().response.status,path)
                    for((path,body) in listOf("/xray/runs" to "{\"year\":2030}","/xray/runs/$id/reading" to "{\"source\":\"regras\"}","/xray/runs/$id/reports" to "{\"filename\":\"teste.pdf\"}","/xray/findings/$id/action" to "{\"status\":\"aberto\",\"note\":\"Conferido\"}"))
                        assertEquals(403,mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body)).andReturn().response.status,path)
                }
                verify(exactly=1) { list.execute() }; verify(exactly=1) { get.execute(any()) }
                for(method in XrayController::class.java.declaredMethods.filter { it.getAnnotation(RequiresPermission::class.java)!=null })
                    assertEquals("XRAY_MANAGE",method.getAnnotation(RequiresPermission::class.java).value)
            } finally { SecurityContextHolder.clearContext() }
        }
    }
    @Test fun `contrato preserva isNew camelCase evidencias opcionais e datas ISO`() {
        val id=UUID.randomUUID(); val ts=java.time.Instant.parse("2030-07-01T12:00:00Z")
        val f=XrayFinding("consistencia","SEM_TOTAL","alta","SEM_TOTAL|ficticio|2030-01","Título fictício","Detalhe fictício",evidence=XrayEvidence(listOf("Campo"),listOf(listOf("Valor"))))
        val mapped=XrayMapper.finding(XrayTrackedFinding(XrayOccurrence(UUID.randomUUID(),id,f),XrayTrack(f.fp,ts,id,id),true,false))
        val tree=mapper.valueToTree<tools.jackson.databind.JsonNode>(mapped)
        assertTrue(tree["isNew"].asBoolean()); assertFalse(tree.has("new"))
        assertEquals("2030-07-01T12:00:00Z",tree["firstSeen"].asString())
        assertTrue(tree.has("updatedBy")); assertTrue(tree["updatedBy"].isNull)
        assertFalse(tree["evidence"].has("mark"))
    }
    @Test fun `mensagens do motor erros de IA e envelopes preservam status HTTP`() {
        val create=mockk<CreateXrayRunUseCase>(); val reading=mockk<WriteXrayReadingUseCase>(); val action=mockk<TreatXrayFindingUseCase>()
        val controller=XrayController(create,mockk(),mockk(),reading,mockk(),mockk(),action,mockk(),mockk())
        val mvc=MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(XrayExceptionHandler(),GlobalExceptionHandler()).build()
        for((failure,status) in listOf(XrayBadRequest("Ano inválido") to 400,XrayMissing("Execução não encontrada") to 404,XrayAiUnavailable("A IA está desativada") to 503,XrayAiInvalid() to 502)) {
            every { reading.execute(any(),any()) } throws failure
            val result=mvc.perform(post("/xray/runs/${UUID.randomUUID()}/reading").contentType(MediaType.APPLICATION_JSON).content("{\"source\":\"ia\"}")).andReturn()
            assertEquals(status,result.response.status)
            val error=mapper.readTree(result.response.contentAsString)
            assertFalse(error["success"].asBoolean()); assertEquals(failure.message,error["error"]["message"].asString())
            assertTrue(error["error"]["details"].isNull)
        }
        every { action.execute(any(),any()) } throws XrayBadRequest("Escreva o que foi feito ou verificado (mínimo de 5 caracteres)")
        val result=mvc.perform(post("/xray/findings/${UUID.randomUUID()}/action").contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"resolvido\"}")).andReturn()
        assertEquals(400,result.response.status)
    }
}
@org.springframework.boot.test.context.TestConfiguration(proxyBeanMethods=false)
@EnableMethodSecurity
class XrayRestTestConfiguration {
    @Bean fun templates()=AnnotationTemplateExpressionDefaults()
    @Bean fun create()=mockk<CreateXrayRunUseCase>()
    @Bean fun list()=mockk<ListXrayRunsQuery>()
    @Bean fun get()=mockk<GetXrayRunQuery>()
    @Bean fun reading()=mockk<WriteXrayReadingUseCase>()
    @Bean fun report()=mockk<RegisterXrayReportUseCase>()
    @Bean fun finding()=mockk<GetXrayFindingQuery>()
    @Bean fun action()=mockk<TreatXrayFindingUseCase>()
    @Bean fun history()=mockk<ListXrayHistoryQuery>()
    @Bean fun controller(create: CreateXrayRunUseCase,list: ListXrayRunsQuery,get: GetXrayRunQuery,reading: WriteXrayReadingUseCase,report: RegisterXrayReportUseCase,finding: GetXrayFindingQuery,action: TreatXrayFindingUseCase,history: ListXrayHistoryQuery)=XrayController(create,list,get,reading,report,finding,action,history,mockk())
}
