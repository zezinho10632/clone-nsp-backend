package com.nsp.dashboard.indicators.adapter.rest

import com.nsp.dashboard.indicators.adapter.rest.request.*
import com.nsp.dashboard.indicators.domain.*
import com.nsp.dashboard.indicators.usecase.command.*
import com.nsp.dashboard.shared.web.*
import io.mockk.*
import jakarta.validation.Validation
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.KotlinModule
import java.time.Instant
import java.util.UUID
import kotlin.test.*

class IndicatorsRestContractTest {
    private val mapper = JsonMapper.builder().addModule(KotlinModule.Builder().build()).build()
    private val fields = listOf(
        listOf("completeWristband", "patientCommunication", "medicationIdentified", "handHygieneAdherence", "fallRiskAssessment", "pressureInjuryRiskAssessment", "fallRiskAssessmentAdmission", "pressureInjuryRiskAssessmentAdmission"),
        listOf("assessedOnAdmission", "highRisk", "mediumRisk", "lowRisk"),
        listOf("assessedOnAdmission", "veryHigh", "highRisk", "mediumRisk", "lowRisk", "moderateRisk", "notAssessed"),
    )
    private val requestTypes = listOf(CreateComplianceIndicatorRequest::class.java, CreateFallRiskAssessmentRequest::class.java, CreatePressureInjuryRiskAssessmentRequest::class.java)
    private val patchTypes = listOf(UpdateComplianceIndicatorRequest::class.java, UpdateFallRiskAssessmentRequest::class.java, UpdatePressureInjuryRiskAssessmentRequest::class.java)
    private val batchTypes = listOf(ComplianceIndicatorBatchRequest::class.java, FallRiskAssessmentBatchRequest::class.java, PressureInjuryRiskAssessmentBatchRequest::class.java)
    private fun input(i: Int): Map<String, Any?> = linkedMapOf<String, Any?>("periodId" to UUID.randomUUID().toString(), "sectorId" to UUID.randomUUID().toString()) + fields[i].associateWith { 12.3456789 }
    @Test fun `respostas preservam campos ordem nulos percentuais decimais e timestamps`() {
        for ((i, kind) in IndicatorKind.entries.withIndex()) {
            val r = IndicatorRecords.create(kind, UUID.randomUUID(), UUID.randomUUID(), fields[i].associateWith { 12.3456789 }, null, Instant.parse("2030-01-01T00:00:00Z"))
            val json = mapper.readValue(mapper.writeValueAsString(IndicatorMapper.toResponse(r)), Map::class.java)
            assertEquals(listOf("id", "periodId", "sectorId") + fields[i] + listOf("createdBy", "createdAt", "updatedAt"), json.keys.toList())
            assertNull(json["createdBy"]); assertEquals("2030-01-01T00:00:00Z", json["createdAt"])
            fields[i].forEach { assertEquals(12.3456789, json[it]) }
        }
    }
    @Test fun `admissoes ausentes continuam nulas no contrato`() {
        val request = mapper.readValue(mapper.writeValueAsString(input(0).filterKeys { !it.endsWith("Admission") }), CreateComplianceIndicatorRequest::class.java)
        assertNull(request.fallRiskAssessmentAdmission); assertNull(request.pressureInjuryRiskAssessmentAdmission)
        assertTrue(IndicatorMapper.toInput(request).values.containsKey("fallRiskAssessmentAdmission"))
    }
    @Test fun `cada campo obrigatorio ausente ou null falha na desserializacao`() {
        for (i in requestTypes.indices) {
            // Conformidade: o app original envia vazio o percentual não preenchido; só período e setor são obrigatórios.
            val required = listOf("periodId", "sectorId") + fields[i].filterNot { i == 0 }
            for (field in required) for (body in listOf(input(i).filterKeys { it != field }, input(i) + (field to null))) {
                assertFailsWith<tools.jackson.core.JacksonException>("campo $field do tipo ${requestTypes[i].simpleName}") { mapper.readValue(mapper.writeValueAsString(body), requestTypes[i]) }
            }
        }
    }
    @Test fun `Bean Validation cobre todos campos em POST PATCH e batch com mensagens pt BR`() {
        Validation.buildDefaultValidatorFactory().use { factory ->
            for (i in requestTypes.indices) for (field in fields[i]) for (bad in listOf(-0.1, 100.1)) {
                val expected = if (bad < 0) "deve ser maior ou igual a 0" else "deve ser menor ou igual a 100"
                val body = input(i) + (field to bad)
                val create = mapper.readValue(mapper.writeValueAsString(body), requestTypes[i])
                val patch = mapper.readValue(mapper.writeValueAsString(mapOf(field to bad)), patchTypes[i])
                val batch = mapper.readValue(mapper.writeValueAsString(mapOf("items" to listOf(body))), batchTypes[i])
                for (request in listOf(create, patch, batch)) {
                    val errors = factory.validator.validate(request)
                    assertEquals(1, errors.size)
                    val error = errors.single(); assertTrue(error.propertyPath.toString().endsWith(field)); assertEquals(expected, error.message)
                }
            }
        }
    }
    @Test fun `PATCH aceita baseUpdatedAt opcional que nao entra nos valores gravados`() {
        val withBase = mapper.readValue("""{"completeWristband":55.5,"baseUpdatedAt":"2026-11-05T10:00:00.123456Z"}""", UpdateComplianceIndicatorRequest::class.java)
        assertEquals(java.time.Instant.parse("2026-11-05T10:00:00.123456Z"), withBase.baseUpdatedAt)
        assertEquals(mapOf<String, Double?>("completeWristband" to 55.5), IndicatorMapper.toInput(withBase))
        for (type in patchTypes) assertEquals(null, mapper.readValue("{}", type).let { type.getMethod("getBaseUpdatedAt").invoke(it) })
    }
    @Test fun `PATCH distingue omissao de null explicito nos campos de admissao`() {
        val omitted = mapper.readValue("{}", UpdateComplianceIndicatorRequest::class.java)
        assertTrue(IndicatorMapper.toInput(omitted).isEmpty())
        val explicit = mapper.readValue("""{"fallRiskAssessmentAdmission":null,"pressureInjuryRiskAssessmentAdmission":45.6789}""", UpdateComplianceIndicatorRequest::class.java)
        val input = IndicatorMapper.toInput(explicit)
        assertTrue(input.containsKey("fallRiskAssessmentAdmission")); assertNull(input["fallRiskAssessmentAdmission"]); assertEquals(45.6789, input["pressureInjuryRiskAssessmentAdmission"])
    }
    @Test fun `lote usa data null status e ordem observados`() {
        val batch = IndicatorBatchResult(3, 1, 1, 1, listOf(IndicatorBatchItem(0, IndicatorItemStatus.CREATED), IndicatorBatchItem(1, IndicatorItemStatus.UPDATED), IndicatorBatchItem(2, IndicatorItemStatus.DUPLICATE)))
        val json = mapper.readValue(mapper.writeValueAsString(IndicatorMapper.toResponse(batch)), Map::class.java)
        assertEquals(listOf("total", "created", "updated", "duplicates", "items"), json.keys.toList())
        for (item in json["items"] as List<*>) {
            val it = item as Map<*, *>; assertEquals(listOf("index", "status", "data", "message"), it.keys.toList()); assertNull(it["data"]); assertNull(it["message"])
        }
    }
    @Test fun `adapter traduz duplicata e validacao do dominio com envelopes e status corretos`() {
        val create = mockk<CreateIndicatorUseCase>()
        val controller = ComplianceIndicatorController(create, mockk(), mockk(), mockk(), mockk())
        val mvc = MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(IndicatorExceptionHandler(), GlobalExceptionHandler()).build()
        val resource = IndicatorRecords.create(IndicatorKind.COMPLIANCE, UUID.randomUUID(), UUID.randomUUID(), fields[0].associateWith { 12.3456789 }, null, Instant.parse("2030-01-01T00:00:00Z"))
        every { create.execute(any(), any()) } throws DuplicateIndicatorException(resource)
        val duplicate = mvc.perform(post("/indicators/compliance").contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(input(0)))).andReturn()
        assertEquals(409, duplicate.response.status)
        val error = mapper.readValue(duplicate.response.contentAsString, Map::class.java)["error"] as Map<*, *>
        assertEquals("DUPLICATE_RESOURCE", error["code"])
        assertEquals(mapper.readValue(mapper.writeValueAsString(IndicatorMapper.toResponse(resource)), Map::class.java), (error["details"] as Map<*, *>)["conflictingResource"])
        every { create.execute(any(), any()) } throws IndicatorValidationException("sectorId", "Setor deve ser o setor do período")
        val invalid = mvc.perform(post("/indicators/compliance").contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(input(0)))).andReturn()
        assertEquals(400, invalid.response.status)
        assertEquals("VALIDATION_ERROR", (mapper.readValue(invalid.response.contentAsString, Map::class.java)["error"] as Map<*, *>)["code"])
    }
}
