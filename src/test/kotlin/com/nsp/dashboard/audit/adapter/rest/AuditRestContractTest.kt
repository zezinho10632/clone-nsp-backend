package com.nsp.dashboard.audit.adapter.rest

import com.nsp.dashboard.audit.domain.*
import com.nsp.dashboard.audit.usecase.query.ListAuditLogsQuery
import com.nsp.dashboard.shared.web.GlobalExceptionHandler
import io.mockk.*
import org.junit.jupiter.api.Test
import org.springframework.http.HttpMethod
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.KotlinModule
import java.time.Instant
import java.util.UUID
import kotlin.test.*

class AuditRestContractTest {
    private val mapper = JsonMapper.builder().addModule(KotlinModule.Builder().build()).build()

    @Test fun `JSON preserva ordem tipos inteiros e campos nulos reais`() {
        fun response(month: Int? = null, year: Int? = null) = AuditLogMapper.toResponse(AuditLog(
            UUID.randomUUID(), UUID.randomUUID(), "autor@exemplo.test", "Autor Fictício", month, year, null,
            AuditAction.INSERT, "Sector", "Criou setor: Fictício", Instant.parse("2030-01-01T00:00:00Z"),
        ))
        val fields = listOf("id", "userId", "userEmail", "userName", "periodMonth", "periodYear", "sectorName", "action", "resource", "details", "createdAt")
        val empty = mapper.readValue(mapper.writeValueAsString(response()), Map::class.java)
        assertEquals(fields, empty.keys.toList())
        for (field in listOf("periodMonth", "periodYear", "sectorName")) { assertTrue(empty.containsKey(field)); assertNull(empty[field]) }
        val period = mapper.readValue(mapper.writeValueAsString(response(1, 2030)), Map::class.java)
        assertEquals(1, period["periodMonth"]); assertEquals(2030, period["periodYear"])
        assertEquals("INSERT", period["action"]); assertEquals("2030-01-01T00:00:00Z", period["createdAt"])
    }
    @Test fun `metodos de mutacao retornam 405 supportedMethods GET sem chamar consulta`() {
        val query = mockk<ListAuditLogsQuery>()
        val mvc = MockMvcBuilders.standaloneSetup(AuditLogController(query, io.mockk.mockk())).setControllerAdvice(GlobalExceptionHandler()).build()
        for (method in listOf("DELETE", "PUT", "PATCH")) {
            val result = mvc.perform(request(HttpMethod.valueOf(method), "/audit-logs")).andReturn()
            assertEquals(405, result.response.status)
            val json = mapper.readValue(result.response.contentAsString, Map::class.java)
            val error = json["error"] as Map<*, *>
            assertEquals("METHOD_NOT_ALLOWED", error["code"])
            val details = error["details"] as Map<*, *>
            assertEquals(method, details["method"]); assertEquals(listOf("GET"), details["supportedMethods"])
        }
        verify(exactly = 0) { query.execute(any(), any()) }
    }
}
