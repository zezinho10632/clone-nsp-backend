package com.nsp.dashboard.migration

import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.files.adapter.persistence.DataImportBatchPersistenceAdapter
import com.nsp.dashboard.files.domain.DataImportKind
import com.nsp.dashboard.files.usecase.command.RecordDataImportBatchUseCase
import com.nsp.dashboard.files.usecase.command.UndoDataImportBatchUseCase
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.authorization.AuthenticatedUser
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import io.mockk.every
import io.mockk.mockk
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
import tools.jackson.databind.ObjectMapper
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.*

/** V40 sobre a V37 com dados fictícios: nada existente muda; lote, foto antes e depois e desfazer pelo adapter real. */
@Testcontainers
class DataImportBatchesMigrationTest {
    companion object {
        @Container @JvmStatic val postgres = PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"))
    }
    private val admin = AuthenticatedUser(UUID.randomUUID(), "admin@exemplo.test", "Admin Fictício", Role.ADMIN, setOf("SPREADSHEET_IMPORT"))
    private val current = mockk<CurrentUserProvider> { every { require() } returns admin }
    private val audit = mockk<RegisterAuditEntryUseCase>(relaxed = true)
    private val clock = Clock.fixed(Instant.parse("2026-12-01T12:00:00Z"), ZoneOffset.UTC)
    private val sectorId = UUID.randomUUID(); private val periodId = UUID.randomUUID(); private val classA = UUID.randomUUID(); private val classB = UUID.randomUUID()

    private fun databaseAt37(name: String): Pair<DriverManagerDataSource, JdbcTemplate> {
        JdbcTemplate(DriverManagerDataSource(postgres.jdbcUrl, postgres.username, postgres.password)).execute("CREATE DATABASE $name")
        val source = DriverManagerDataSource(postgres.jdbcUrl.replace("/${postgres.databaseName}", "/$name"), postgres.username, postgres.password)
        Flyway.configure().dataSource(source).target("37").load().migrate()
        val jdbc = JdbcTemplate(source)
        jdbc.update("INSERT INTO sectors(id,name,created_at,updated_at) VALUES (?,'ALA FICTÍCIA',now(),now())", sectorId)
        jdbc.update("INSERT INTO periods(id,sector_id,month,year,created_at,updated_at) VALUES (?,?,11,2026,now(),now())", periodId, sectorId)
        for ((id, n) in listOf(classA to "INCIDENTE FICTÍCIO", classB to "NEAR MISS FICTÍCIO"))
            jdbc.update("INSERT INTO classifications(id,name,created_at,updated_at) VALUES (?,?,now(),now())", id, n)
        return source to jdbc
    }
    private fun dump(jdbc: JdbcTemplate) = listOf("compliance_indicators", "notifications_by_classification", "notifications_by_description", "notification_totals").joinToString("|") { t ->
        jdbc.queryForObject("SELECT coalesce(jsonb_agg(to_jsonb(x) ORDER BY x.id),'[]'::jsonb)::text FROM $t x", String::class.java)!! }

    @Test fun `V40 so cria tabelas vazias e protege a forma do lote`() {
        val (source, jdbc) = databaseAt37("v40_estrutura")
        jdbc.update("INSERT INTO notification_totals(id,sector_id,period_id,total_quantity,created_at,updated_at) VALUES (?,?,?,4,now(),now())", UUID.randomUUID(), sectorId, periodId)
        val before = dump(jdbc)
        Flyway.configure().dataSource(source).load().migrate()
        assertEquals(before, dump(jdbc))
        for (table in listOf("data_import_batches", "data_import_batch_items")) assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM $table", Int::class.java), table)
        val batch = UUID.randomUUID()
        jdbc.update("INSERT INTO data_import_batches(id,kind,file_name,year,loaded_by,loaded_by_name,loaded_at) VALUES (?,'MONTHLY','f.xlsx',2026,?,'Admin Fictício',now())", batch, admin.id)
        assertFailsWith<DataIntegrityViolationException> { jdbc.update("INSERT INTO data_import_batches(id,kind,file_name,year,loaded_by,loaded_by_name,loaded_at) VALUES (?,'OUTRO','f',2026,?,'A',now())", UUID.randomUUID(), admin.id) }
        // criada não tem linha anterior; atualizada precisa ter; apagada não tem updated_at guardado.
        assertFailsWith<DataIntegrityViolationException> { jdbc.update("INSERT INTO data_import_batch_items(batch_id,table_name,row_id,period_id,action,previous,saved_updated_at) VALUES (?,'adverse_events',?,?,'updated',NULL,now())", batch, UUID.randomUUID(), periodId) }
        assertFailsWith<DataIntegrityViolationException> { jdbc.update("INSERT INTO data_import_batch_items(batch_id,table_name,row_id,period_id,action,previous,saved_updated_at) VALUES (?,'adverse_events',?,?,'deleted','{}',now())", batch, UUID.randomUUID(), periodId) }
    }

    @Test fun `carga e desfazer pelo banco devolvem as linhas identicas e respeitam o que mudou depois`() {
        val (source, jdbc) = databaseAt37("v40_desfazer")
        val original = UUID.randomUUID(); val manual = UUID.randomUUID(); val description = UUID.randomUUID()
        jdbc.update("INSERT INTO notifications_by_classification(id,sector_id,period_id,classification_id,quantity,created_at,updated_at) VALUES (?,?,?,?,2,'2026-11-05T10:00:00.123456Z','2026-11-05T10:00:00.123456Z')", original, sectorId, periodId, classA)
        jdbc.update("INSERT INTO notifications_by_classification(id,sector_id,period_id,classification_id,quantity,created_at,updated_at) VALUES (?,?,?,?,8,'2026-11-05T10:00:00Z','2026-11-05T10:00:00Z')", manual, sectorId, periodId, classB)
        jdbc.update("INSERT INTO notifications_by_description(id,sector_id,period_id,description,description_quantity,created_at,updated_at) VALUES (?,?,?,'Texto Fictício',3,'2026-11-05T10:00:00Z','2026-11-05T10:00:00Z')", description, sectorId, periodId)
        Flyway.configure().dataSource(source).load().migrate()
        val before = dump(jdbc)
        val named = NamedParameterJdbcTemplate(source)
        val batches = DataImportBatchPersistenceAdapter(named, ObjectMapper())
        val recorder = RecordDataImportBatchUseCase(batches, current, clock)
        val recorded = recorder.around(DataImportKind.NOTIFICATION_LIST, "lista fictícia.xlsx", 2026, listOf(periodId)) {
            // O que a lista faria: troca a quantidade, cria um total, apaga a classificação e a descrição lançadas à mão.
            jdbc.update("UPDATE notifications_by_classification SET quantity = 6, updated_at = '2026-12-01T12:00:00Z' WHERE id = ?", original)
            jdbc.update("INSERT INTO notification_totals(id,sector_id,period_id,total_quantity,created_at,updated_at) VALUES (?,?,?,6,'2026-12-01T12:00:00Z','2026-12-01T12:00:00Z')", UUID.randomUUID(), sectorId, periodId)
            jdbc.update("DELETE FROM notifications_by_classification WHERE id = ?", manual)
            jdbc.update("DELETE FROM notifications_by_description WHERE id = ?", description)
        }
        val batch = batches.get(recorded.batchId!!, false)!!
        assertEquals(listOf(1, 1, 2), listOf(batch.created, batch.updated, batch.deleted)); assertEquals(11, batch.months.single().month)
        val undo = UndoDataImportBatchUseCase(batches, current, audit, clock)
        val check = undo.execute(batch.id, dry = true)
        assertEquals(listOf(1, 1, 2), listOf(check.deleted, check.restored, check.reinserted))
        assertNotEquals(before, dump(jdbc))   // o ensaio não mexeu em nada
        // Alguém corrige a classificação na tela depois da carga: o desfazer a deixa como está.
        jdbc.update("UPDATE notifications_by_classification SET quantity = 7, updated_at = '2026-12-02T09:00:00Z' WHERE id = ?", original)
        val kept = undo.execute(batch.id, dry = true)
        assertEquals(listOf(1, 0, 2, 1), listOf(kept.deleted, kept.restored, kept.reinserted, kept.keptChangedLater))
        jdbc.update("UPDATE notifications_by_classification SET quantity = 6, updated_at = '2026-12-01T12:00:00Z' WHERE id = ?", original)
        undo.execute(batch.id, dry = false)
        assertEquals(before, dump(jdbc))      // linha por linha, inclusive microssegundos, coluna gerada e quem não foi tocado
        assertNotNull(batches.get(batch.id, false)!!.undoneAt)
        assertEquals(1, batches.list(10).size)
    }
}
