package com.nsp.dashboard.monitoring

import com.nsp.dashboard.monitoring.adapter.persistence.MonitoringPersistenceAdapter
import com.nsp.dashboard.monitoring.domain.MonitoringFields
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import org.junit.jupiter.api.Test
import org.springframework.jdbc.core.RowMapper
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.KotlinModule
import java.sql.ResultSet
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** O adaptador grava e lê o perfil `neonatal` junto com o padrão (JSONB da versão). Dados fictícios. */
class MonitoringFieldsPersistenceTest {
    private val mapper = JsonMapper.builder().addModule(KotlinModule.Builder().build()).build()

    @Test fun `grava e le o perfil neonatal da configuracao`() {
        val fields = MonitoringFixtures.fieldsWithNeonatal()
        assertTrue(fields.neonatal.isNotEmpty())
        val jdbc = mockk<NamedParameterJdbcTemplate>()
        val params = slot<Map<String, *>>()
        every { jdbc.update(any<String>(), capture(params)) } returns 1
        val repository = MonitoringPersistenceAdapter(jdbc, mapper)
        repository.saveFields(fields)

        val rs = mockk<ResultSet>()
        every { rs.getString(1) } answers { params.captured["payload"] as String }
        every { jdbc.query(any<String>(), any<Map<String, *>>(), any<RowMapper<MonitoringFields>>()) } answers { listOf(thirdArg<RowMapper<MonitoringFields>>().mapRow(rs, 0)) }
        val loaded = repository.fields()

        assertEquals(fields, loaded)
        assertEquals(fields.neonatal, loaded.neonatal)
        assertEquals(listOf("01", "02", "03", "06", "07", "71"), loaded.neonatal.keys.sorted())
    }
}
