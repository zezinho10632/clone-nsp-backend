package com.nsp.dashboard.migration

import com.nsp.dashboard.monitoring.adapter.persistence.MonitoringColumnAliasPersistenceAdapter
import com.nsp.dashboard.monitoring.adapter.persistence.MonitoringImportBatchPersistenceAdapter
import com.nsp.dashboard.monitoring.adapter.persistence.MonitoringPersistenceAdapter
import com.nsp.dashboard.monitoring.domain.*
import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Test
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName
import tools.jackson.module.kotlin.jacksonObjectMapper
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlin.test.*

/** V39 sobre a V38 com dados fictícios: nada existente muda; lote, desfazer (to_jsonb + UPDATE que preserva o histórico) e colunas ensinadas pelos adapters. */
@Testcontainers
class MonitoringImportBatchesMigrationTest {
    companion object { @Container @JvmStatic val postgres = PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine")) }
    private val mapper = jacksonObjectMapper()
    private val person = UUID.fromString("c09f5361-81b9-474f-879f-ea3bb2a0936a")
    private val sector = UUID.fromString("83996e55-4bfc-5b52-a63b-b89809afd8b3")
    private val period = UUID.randomUUID()
    private val user = MonitoringUser(person, "Pessoa Fictícia", "pessoa@exemplo.test")
    private val at: Instant = Instant.parse("2026-11-10T12:00:00Z").truncatedTo(ChronoUnit.MICROS)

    private fun databaseAt38(name: String): Pair<DriverManagerDataSource, JdbcTemplate> {
        JdbcTemplate(DriverManagerDataSource(postgres.jdbcUrl, postgres.username, postgres.password)).execute("CREATE DATABASE $name")
        val source = DriverManagerDataSource(postgres.jdbcUrl.replace("/${postgres.databaseName}", "/$name"), postgres.username, postgres.password)
        Flyway.configure().dataSource(source).target("38").load().migrate()
        val jdbc = JdbcTemplate(source)
        jdbc.update("INSERT INTO users(id,name,email,password_hash,role,created_at,updated_at) VALUES (?,?,?,'ficticio','COLLABORATOR',now(),now())", person, user.name, user.email)
        jdbc.update("INSERT INTO sectors(id,name,created_at,updated_at) VALUES (?,'Unidade Fictícia',now(),now())", sector)
        jdbc.update("INSERT INTO periods(id,sector_id,month,year,created_at,updated_at) VALUES (?,?,10,2026,now(),now())", period, sector)
        return source to jdbc
    }
    private fun entry(id: UUID, answer: String, updatedAt: Instant = at) = MonitoringEntry(id, period,
        MonitoringEntryData("patient", "2026-10", sector, "AB", "9000001", answers = mapOf("01" to mapOf("pulseira" to answer))), user, at, user, updatedAt, fieldsVersion = 1)
    private fun snapshot(jdbc: JdbcTemplate) = jdbc.queryForObject("SELECT coalesce(jsonb_agg(to_jsonb(e) ORDER BY e.id),'[]'::jsonb)::text FROM monitoring_entries e", String::class.java)!!

    @Test fun `V39 nao muda lancamentos, cria as tabelas vazias e recusa item sem registro anterior`() {
        val (source, jdbc) = databaseAt38("v39_estrutura")
        val repository = MonitoringPersistenceAdapter(NamedParameterJdbcTemplate(source), mapper)
        repository.saveEntry(entry(UUID.randomUUID(), "SIM"))
        jdbc.update("INSERT INTO monitoring_fixes VALUES (?,?,?,'{}'::jsonb)", UUID.randomUUID(), jdbc.queryForObject("SELECT id FROM monitoring_entries", UUID::class.java), period)
        val before = snapshot(jdbc); val permissions = jdbc.queryForObject("SELECT count(*) FROM permissions", Int::class.java)
        Flyway.configure().dataSource(source).target("39").load().migrate()
        assertEquals(before, snapshot(jdbc))
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM monitoring_fixes", Int::class.java))
        assertEquals(permissions, jdbc.queryForObject("SELECT count(*) FROM permissions", Int::class.java), "a permissão é a da carga: nenhuma nova")
        for (table in listOf("monitoring_import_batches", "monitoring_import_batch_items", "monitoring_column_aliases"))
            assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM $table", Int::class.java), table)
        assertEquals("39", jdbc.queryForObject("SELECT version FROM flyway_schema_history WHERE success ORDER BY installed_rank DESC LIMIT 1", String::class.java))
        val batch = UUID.randomUUID()
        jdbc.update("INSERT INTO monitoring_import_batches(id,file_name,loaded_by,loaded_by_name,loaded_at) VALUES (?,'f.xlsx',?,'Pessoa',now())", batch, person)
        assertFailsWith<DataIntegrityViolationException> { jdbc.update("""INSERT INTO monitoring_import_batch_items(batch_id,entry_id,action,competence,sector_id,previous,saved_updated_at)
            VALUES (?,?,'updated','2026-10',?,NULL,now())""", batch, UUID.randomUUID(), sector) }
        assertFailsWith<DataIntegrityViolationException> { jdbc.update("""INSERT INTO monitoring_import_batch_items(batch_id,entry_id,action,competence,sector_id,previous,saved_updated_at)
            VALUES (?,?,'created','2026-10',?,'{}'::jsonb,now())""", batch, UUID.randomUUID(), sector) }
    }

    @Test fun `desfazer pelo banco volta o lancamento exato, guarda o historico e apaga o criado`() {
        val (source, jdbc) = databaseAt38("v39_desfazer")
        Flyway.configure().dataSource(source).load().migrate()
        val named = NamedParameterJdbcTemplate(source)
        val repository = MonitoringPersistenceAdapter(named, mapper); val batches = MonitoringImportBatchPersistenceAdapter(named, mapper)
        val updatedId = UUID.randomUUID(); val createdId = UUID.randomUUID()
        repository.saveEntry(entry(updatedId, "SIM").copy(offline = true, deviceAt = at))
        val before = snapshot(jdbc)
        val original = repository.entry(updatedId)!!
        val id = UUID.randomUUID(); val loaded = at.plusSeconds(60)
        batches.create(MonitoringImportBatch(id, "outubro.xlsx", emptyList(), person, user.name, loaded))
        batches.record(id, MonitoringImportBatchItem(updatedId, MonitoringImportBatchAction.UPDATED, "2026-10", sector, loaded))
        repository.saveEntry(entry(updatedId, "NÃO", loaded))
        batches.record(id, MonitoringImportBatchItem(createdId, MonitoringImportBatchAction.CREATED, "2026-10", sector, loaded))
        repository.saveEntry(entry(createdId, "SIM", loaded))
        repository.appendFix(MonitoringFix(UUID.randomUUID(), updatedId, sector, "Unidade", "2026-10", "AB", "answers.01.pulseira", "Pulseira", "SIM", "NÃO", "Planilha", false, person, user.name, user.email, loaded), period)
        batches.finish(id, listOf(MonitoringImportBatchMonth("2026-10", 1, 1, 0, 0)))

        val listed = batches.list(10).single()
        assertEquals(listOf(1, 1, "outubro.xlsx"), listOf(listed.created, listed.updated, listed.fileName))
        assertEquals(loaded, batches.items(id).first { it.entryId == updatedId }.savedUpdatedAt)
        assertEquals(original.data, batches.previous(id, updatedId)!!.data)
        assertNull(batches.previous(id, createdId))

        batches.restore(id, updatedId); batches.remove(createdId)
        assertEquals(before, snapshot(jdbc), "volta a linha inteira, inclusive offline e device_at")
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM monitoring_fixes", Int::class.java), "o histórico de correções fica")
        batches.markUndone(id, person, user.name, loaded.plusSeconds(5))
        assertTrue(batches.get(id)!!.undone)
        assertEquals(user.name, batches.get(id, lock = true)!!.undoneByName)
    }

    @Test fun `colunas ensinadas sao lembradas por aba, atualizadas e esquecidas`() {
        val (source, _) = databaseAt38("v39_colunas")
        Flyway.configure().dataSource(source).load().migrate()
        val aliases = MonitoringColumnAliasPersistenceAdapter(NamedParameterJdbcTemplate(source))
        aliases.save(MonitoringColumnAlias("M06 ORIENTACAO", "06:orientacao", "Orientação", person, user.name, at))
        aliases.save(MonitoringColumnAlias("M07 ORIENTACAO", "07:orientacao", "Orientação", person, user.name, at))
        aliases.save(MonitoringColumnAlias("M06 ORIENTACAO", "06:folder", "Orientação", person, user.name, at.plusSeconds(1)))
        assertEquals(mapOf("M06 ORIENTACAO" to "06:folder", "M07 ORIENTACAO" to "07:orientacao"), aliases.list().associate { it.key to it.target })
        assertTrue(aliases.delete("M06 ORIENTACAO")); assertFalse(aliases.delete("M06 ORIENTACAO"))
        assertEquals(listOf("M07 ORIENTACAO"), aliases.list().map { it.key })
    }
}
