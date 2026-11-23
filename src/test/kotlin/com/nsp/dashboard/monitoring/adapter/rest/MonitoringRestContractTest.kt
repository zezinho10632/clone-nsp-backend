package com.nsp.dashboard.monitoring.adapter.rest

import com.nsp.dashboard.monitoring.MonitoringFixtures as F
import com.nsp.dashboard.monitoring.adapter.rest.request.*
import com.nsp.dashboard.monitoring.domain.*
import com.nsp.dashboard.monitoring.usecase.command.*
import com.nsp.dashboard.shared.domain.*
import com.nsp.dashboard.shared.web.*
import io.mockk.*
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import tools.jackson.module.kotlin.jacksonObjectMapper
import java.util.UUID
import kotlin.test.*

class MonitoringRestContractTest {
    private val json = jacksonObjectMapper()
    @Test fun `quantidades rejeitam decimais texto overflow e null sem truncamento`() {
        val valid = mapOf("competence" to "2026-10", "sectorId" to F.sectorId, "collaboratorId" to F.user.id)
        for (invalid in listOf(15.5, "15", 2147483648L, null)) assertFailsWith<tools.jackson.core.JacksonException> {
            json.readValue(json.writeValueAsString(valid + ("quotas" to mapOf("01" to invalid))), SaveMonitoringDistributionRequest::class.java)
        }
    }
    @Test fun `mapas de respostas rejeitam null na desserializacao`() {
        val body = mapOf("kind" to "patient", "competence" to "2026-10", "sectorId" to F.sectorId, "name" to "Paciente Fictício Alfa", "record" to "FIC-17017", "answers" to mapOf("01" to mapOf("pulseira" to null)))
        assertFailsWith<tools.jackson.core.JacksonException> { json.readValue(json.writeValueAsString(body), SaveMonitoringEntryRequest::class.java) }
    }
    @Test fun `metadados do aparelho sao ignorados e o id da rota prevalece`() {
        val id = UUID.randomUUID()
        val body = mapOf("id" to UUID.randomUUID(), "kind" to "patient", "competence" to "2026-10", "sectorId" to F.sectorId, "name" to "Paciente Fictício Alfa", "record" to "FIC-17017", "createdBy" to mapOf("id" to UUID.randomUUID()), "createdAt" to "2000-01-01T00:00:00Z", "deleted" to true)
        val parsed = json.readValue(json.writeValueAsString(body), SaveMonitoringEntryRequest::class.java)
        assertEquals(id, MonitoringMapper.input(id, parsed).id)
        assertEquals(F.patient(), MonitoringMapper.input(id, parsed).entry)
    }
    @Test fun `envelope e resultado expoem oito campos oficiais nulos sem imputar zero`() {
        val result = MonitoringMapper.result(MonitoringCalculations.calculate(emptyList(), F.fields()).result)
        val tree = json.readTree(json.writeValueAsString(ApiResponse.ok(result)))
        assertEquals(listOf("data", "message", "success"), tree.propertyNames().toList())
        assertEquals(8, tree["data"]["complianceIndicator"].size())
        assertTrue(tree["data"]["complianceIndicator"].properties().all { it.value.isNull })
        assertTrue(tree["data"]["pressureInjuryRisk"]["mediumRisk"].isNull)
    }
    @Test fun `REST traduz erros 400 403 409 422 e 423 com envelope existente`() {
        val save = mockk<SaveMonitoringEntryUseCase>()
        val controller = MonitoringController(mockk(), mockk(), mockk(), mockk(), mockk(), mockk(), save, mockk(), mockk(), mockk(), mockk(), mockk(), mockk(), mockk(), mockk(), mockk(), mockk(), mockk())
        val mvc = MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(MonitoringExceptionHandler(), GlobalExceptionHandler()).build()
        val body = mapOf("kind" to "patient", "competence" to "2026-10", "sectorId" to F.sectorId, "name" to "Paciente Fictício Alfa", "record" to "FIC-17017")
        for ((failure, status) in listOf(ValidationException("name", "Valor inválido") to 400, AccessDeniedException() to 403, ConflictException("Outra unidade") to 409, MonitoringReasonException() to 422, MonitoringClosedException() to 423)) {
            every { save.execute(any()) } throws failure
            val result = mvc.perform(put("/monitoring/entries/${UUID.randomUUID()}").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andReturn()
            assertEquals(status, result.response.status, result.response.contentAsString)
            val tree = json.readTree(result.response.contentAsString)
            assertFalse(tree["success"].asBoolean()); assertEquals(failure.code, tree["error"]["code"].asString())
            assertTrue(tree["error"].has("requestId"))
        }
    }
}
