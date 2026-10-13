package com.nsp.dashboard.organization.adapter.rest

import com.nsp.dashboard.organization.adapter.rest.request.UpdatePeriodStatusRequest
import com.nsp.dashboard.organization.domain.*
import com.nsp.dashboard.organization.usecase.query.PeriodsPage
import org.junit.jupiter.api.Test
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.KotlinModule
import java.time.Instant
import java.util.UUID
import kotlin.test.*

class OrganizationRestContractTest {
    private val mapper = JsonMapper.builder().addModule(KotlinModule.Builder().build()).build()
    private val now = Instant.parse("2030-01-01T00:00:00Z")

    private fun fields(value: Any): List<String> {
        val serialized = mapper.writeValueAsString(value)
        return mapper.readValue(serialized, Map::class.java).keys.map { it.toString() }
    }
    @Test fun `setor omite autor ausente e preserva ordem observada`() {
        val s = Sector.create("Setor Fictício", now, null)
        assertEquals(listOf("id", "name", "active", "createdAt", "updatedAt"), fields(SectorMapper.toResponse(s)))
        val authored = Sector.create("Outro Fictício", now, UUID.randomUUID())
        assertEquals(listOf("id", "name", "active", "createdAt", "updatedAt", "createdBy"), fields(SectorMapper.toResponse(authored)))
    }
    @Test fun `periodo preserva campo sectorName nulo e ordem`() {
        val p = Period.create(UUID.randomUUID(), 1, 2030, now)
        val response = PeriodMapper.toResponse(p)
        assertEquals(listOf("id", "sectorId", "month", "year", "active", "status", "createdAt", "updatedAt", "sectorName"), fields(response))
        val parsed = mapper.readValue(mapper.writeValueAsString(response), Map::class.java)
        assertTrue(parsed.containsKey("sectorName")); assertNull(parsed["sectorName"])
    }
    @Test fun `PATCH permite somente status e campo obrigatorio ilegivel gera falha de leitura`() {
        assertEquals("OPEN", mapper.readValue("""{"status":"OPEN"}""", UpdatePeriodStatusRequest::class.java).status)
        for (json in listOf("{}", """{"active":false}""", """{"status":null}""", """{"status":"OPEN","active":false}""")) {
            assertFailsWith<tools.jackson.core.JacksonException> { mapper.readValue(json, UpdatePeriodStatusRequest::class.java) }
        }
    }
    @Test fun `mapper agrega pagina por setor ano e ordena meses mantendo metadados`() {
        val s = UUID.randomUUID()
        val values = listOf(Period.create(s, 2, 2030, now), Period.create(s, 1, 2030, now), Period.create(s, 1, 2029, now))
        val r = PeriodMapper.toResponse(PeriodsPage(PageImpl(values, PageRequest.of(0, 3), 9), mapOf(s to "Setor Fictício")))
        assertEquals("GROUPED_BY_SECTOR", r.mode)
        assertEquals(9L, r.totalElements); assertEquals(3, r.totalPages); assertFalse(r.last)
        assertEquals(listOf(2030, 2029), r.sectors.single().years.map { it.year })
        assertEquals(listOf(1, 2), r.sectors.single().years.first().periods.map { it.month })
        assertTrue(r.periods.isEmpty()); assertTrue(r.years.isEmpty())
    }
    @Test fun `mapper FLAT preenche somente periodos e preserva ordem da pagina`() {
        val s = UUID.randomUUID()
        val values = listOf(Period.create(s, 2, 2030, now), Period.create(s, 1, 2030, now))
        val r = PeriodMapper.toResponse(PeriodsPage(PageImpl(values, PageRequest.of(0, 2), 2), mapOf(s to "Setor Fictício"), flat = true))
        assertEquals("FLAT", r.mode)
        assertEquals(listOf(2, 1), r.periods.map { it.month })
        assertTrue(r.years.isEmpty()); assertTrue(r.sectors.isEmpty())
        assertEquals(2L, r.totalElements)
    }

}
