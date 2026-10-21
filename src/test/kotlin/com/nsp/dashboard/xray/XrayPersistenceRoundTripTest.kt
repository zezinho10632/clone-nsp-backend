package com.nsp.dashboard.xray

import com.nsp.dashboard.xray.adapter.persistence.XrayPersistenceAdapter
import com.nsp.dashboard.xray.domain.*
import io.mockk.*
import org.junit.jupiter.api.Test
import org.springframework.jdbc.core.RowMapper
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.KotlinModule
import java.sql.ResultSet
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID
import kotlin.test.*

class XrayPersistenceRoundTripTest {
    @Test fun `JSONB conserva tipos genericos de panorama prioridades evidencias e leitura`() {
        val mapper=JsonMapper.builder().addModule(KotlinModule.Builder().build()).build()
        val fixture=mapper.readTree(java.nio.file.Path.of("src/test/resources/xray/all-rules.json").toFile())
        val data=mapper.treeToValue(fixture["data"],XrayData::class.java)
        val analysis=XrayAnalyzer.analyze(data,XrayScope(2030,1,6))
        val ts=Instant.parse("2030-07-01T12:00:00Z")
        val run=XrayRun(UUID.randomUUID(),ts,"ficticio@exemplo.test","Autor Fictício",analysis.scope.key(),"Escopo fictício",analysis.copy(findings=emptyList()),XrayRuleReading.read(analysis,"Escopo fictício"),"regras",ts,"Sistema (Raio-X)",durationMs=15,number=2)
        val jdbc=mockk<NamedParameterJdbcTemplate>()
        val params=slot<Map<String,*>>()
        every { jdbc.update(any<String>(),capture(params)) } returns 1
        val repository=XrayPersistenceAdapter(jdbc,mapper); repository.insertRun(run)
        val rs=mockk<ResultSet>()
        val columns=mapOf("user_email" to "email","user_name" to "name","scope_key" to "key","scope_label" to "label","not_loaded" to "notLoaded","narrative_source" to "source","narrative_model" to "model","narrative_by" to "by")
        every { rs.getString(any<String>()) } answers { params.captured[columns[firstArg<String>()] ?: firstArg<String>()] as? String }
        every { rs.getObject("id",UUID::class.java) } returns run.id
        every { rs.getTimestamp(any<String>()) } returns Timestamp.from(ts)
        every { rs.getLong("duration_ms") } returns 15
        every { rs.getLong("run_seq") } returns 2
        every { jdbc.query(any<String>(),any<Map<String,*>>(),any<RowMapper<XrayRun>>()) } answers { listOf(thirdArg<RowMapper<XrayRun>>().mapRow(rs,0)!!) }
        val loaded=repository.run(run.id)!!
        assertEquals(run,loaded)
        // Acesso tipado falha se List<XrayPanorama>/List<XrayPriority> tiver virado LinkedHashMap por apagamento de tipo.
        assertEquals(analysis.panorama.first().cells,loaded.analysis.panorama.first().cells)
        assertEquals(analysis.priorities.first().reasons,loaded.analysis.priorities.first().reasons)
        assertEquals(run.narrative.leituras.first().mostra,loaded.narrative.leituras.first().mostra)
    }
}
