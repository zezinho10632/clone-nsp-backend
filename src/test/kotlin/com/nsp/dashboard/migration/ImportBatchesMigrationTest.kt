package com.nsp.dashboard.migration

import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.birth.adapter.persistence.BirthColumnAliasPersistenceAdapter
import com.nsp.dashboard.birth.adapter.persistence.BirthImportBatchPersistenceAdapter
import com.nsp.dashboard.birth.adapter.persistence.BirthMonthDeletionPersistenceAdapter
import com.nsp.dashboard.birth.adapter.persistence.BirthPersistenceAdapter
import com.nsp.dashboard.birth.domain.*
import com.nsp.dashboard.birth.usecase.authorization.BirthAccessPolicy
import com.nsp.dashboard.birth.usecase.command.DeleteBirthMonthUseCase
import com.nsp.dashboard.birth.usecase.command.UndoBirthImportBatchUseCase
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.authorization.AuthenticatedUser
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.surgery.adapter.persistence.SurgeryColumnAliasPersistenceAdapter
import com.nsp.dashboard.surgery.adapter.persistence.SurgeryImportBatchPersistenceAdapter
import com.nsp.dashboard.surgery.adapter.persistence.SurgeryMonthDeletionPersistenceAdapter
import com.nsp.dashboard.surgery.adapter.persistence.SurgeryPersistenceAdapter
import com.nsp.dashboard.surgery.domain.*
import com.nsp.dashboard.surgery.usecase.authorization.SurgeryAccessPolicy
import com.nsp.dashboard.surgery.usecase.command.DeleteSurgeryMonthUseCase
import com.nsp.dashboard.surgery.usecase.command.UndoSurgeryImportBatchUseCase
import com.nsp.dashboard.surgery.usecase.port.SurgeryImportPeriodPort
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
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlin.test.*

/** V36 sobre a V35 com dados fictícios: nada existente muda; lote, desfazer (to_jsonb/jsonb_populate_record), colunas e apagar mês pelos adapters. */
@Testcontainers
class ImportBatchesMigrationTest {
    companion object {
        @Container @JvmStatic val postgres = PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"))
    }

    private val admin = AuthenticatedUser(UUID.randomUUID(),"admin@exemplo.test","Admin Fictício",Role.ADMIN,
        setOf("SURGERY_CENTRAL_VIEW","SURGERY_MONTH_DELETE","BIRTH_CENTRAL_VIEW","BIRTH_MONTH_DELETE"))
    private val current = mockk<CurrentUserProvider> { every { require() } returns admin }
    private val audit = mockk<RegisterAuditEntryUseCase>(relaxed = true)
    private val clock = Clock.fixed(Instant.parse("2026-11-23T12:00:00Z"),ZoneOffset.UTC)
    private val openPeriods = object: SurgeryImportPeriodPort { override fun closed(sector: String, competence: String, lock: Boolean) = false }

    private fun databaseAt35(name: String): Pair<DriverManagerDataSource, JdbcTemplate> {
        JdbcTemplate(DriverManagerDataSource(postgres.jdbcUrl, postgres.username, postgres.password)).execute("CREATE DATABASE $name")
        val source = DriverManagerDataSource(postgres.jdbcUrl.replace("/${postgres.databaseName}", "/$name"), postgres.username, postgres.password)
        Flyway.configure().dataSource(source).target("35").load().migrate()
        val jdbc = JdbcTemplate(source)
        for ((id, origin) in listOf("FIC-S1" to "planilha", "FIC-S2" to "sistema"))
            jdbc.update("""INSERT INTO surgery_checklists(id,competence,sector,origin,unit,procedure_date,initials,record,answers,collaborators,created_at,updated_at)
                VALUES (?,'2026-10','HH',?,'1B','2026-10-03','AB','999001','{"alergia":"NÃO"}','{"cirurgiao":"Profissional Fictício"}','2026-10-04T10:00:00.123456Z','2026-10-04T10:00:00.123456Z')""", id, origin)
        jdbc.update("""INSERT INTO birth_checklists(id,competence,origin,birth_date,initials,record,answers,details,multi,blood_loss_ml,created_at,updated_at)
            VALUES ('FIC-P1','2026-10','planilha','2026-10-05','CD','999002','{"jejum":"SIM"}','{"jejum":"8 horas"}','{"categorias":["ENFERMEIRA"]}',250,'2026-10-06T10:00:00Z','2026-10-06T10:00:00Z')""")
        return source to jdbc
    }

    private fun snapshot(jdbc: JdbcTemplate, table: String) = jdbc.queryForObject(
        "SELECT coalesce(jsonb_object_agg(id,to_jsonb(t) - 'screen_edited_at'),'{}'::jsonb)::text FROM $table t", String::class.java)

    @Test fun `V36 nao muda checklists, cria tabelas e da apagar mes so ao ADMIN`() {
        val (source, jdbc) = databaseAt35("v36_estrutura")
        val surgery = snapshot(jdbc, "surgery_checklists"); val birth = snapshot(jdbc, "birth_checklists")
        Flyway.configure().dataSource(source).load().migrate()
        assertEquals(surgery, snapshot(jdbc, "surgery_checklists")); assertEquals(birth, snapshot(jdbc, "birth_checklists"))
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM surgery_checklists WHERE screen_edited_at IS NOT NULL", Int::class.java))
        for (table in listOf("surgery_import_batches","surgery_import_batch_items","surgery_column_aliases","surgery_month_deletions",
                "birth_import_batches","birth_import_batch_items","birth_column_aliases","birth_month_deletions"))
            assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM $table", Int::class.java), table)
        val roles = jdbc.queryForList("""SELECT p.name || ':' || rp.role FROM permissions p LEFT JOIN role_permissions rp ON rp.permission_id = p.id
            WHERE p.name IN ('SURGERY_MONTH_DELETE','BIRTH_MONTH_DELETE') ORDER BY 1""", String::class.java)
        assertEquals(listOf("BIRTH_MONTH_DELETE:ADMIN","SURGERY_MONTH_DELETE:ADMIN"), roles)
        // Até a V37 eram 78 permissões; as migrações novas (V38 em diante) entram com sort_order acima de 78.
        assertEquals(78, jdbc.queryForObject("SELECT count(*) FROM permissions WHERE sort_order <= 78", Int::class.java))
        // Item "criado" não pode ter registro anterior; "atualizado" precisa ter.
        val batch = UUID.randomUUID()
        jdbc.update("INSERT INTO surgery_import_batches(id,file_name,loaded_by,loaded_by_name,loaded_at) VALUES (?,'f.xlsx',?,'Admin Fictício',now())", batch, admin.id)
        assertFailsWith<DataIntegrityViolationException> { jdbc.update("""INSERT INTO surgery_import_batch_items(batch_id,checklist_id,action,competence,previous,saved_updated_at)
            VALUES (?,'X','updated','2026-10',NULL,now())""", batch) }
        assertFailsWith<DataIntegrityViolationException> { jdbc.update("INSERT INTO surgery_import_batches(id,file_name,sector,loaded_by,loaded_by_name,loaded_at) VALUES (?,'f',?,?,'A',now())",
            UUID.randomUUID(), "XX", admin.id) }
    }

    @Test fun `desfazer pelo banco volta a linha anterior exata e apaga a criada`() {
        val (source, jdbc) = databaseAt35("v36_desfazer")
        Flyway.configure().dataSource(source).load().migrate()
        val named = NamedParameterJdbcTemplate(source); val mapper = ObjectMapper()
        val repository = SurgeryPersistenceAdapter(named, mapper); val batches = SurgeryImportBatchPersistenceAdapter(named, mapper)
        val before = snapshot(jdbc, "surgery_checklists")
        val original = repository.get("FIC-S1")!!
        val at = clock.instant().truncatedTo(ChronoUnit.MICROS)
        val id = UUID.randomUUID()
        batches.create(SurgeryImportBatch(id,"outubro.xlsx","HH",emptyList(),admin.id,admin.name,at))
        batches.record(id, SurgeryImportBatchItem("FIC-S1",SurgeryImportBatchAction.UPDATED,"2026-10",at))
        repository.save(original.copy(answers = mapOf("alergia" to "SIM"), updatedAt = at, updatedBy = admin.name))
        batches.record(id, SurgeryImportBatchItem("FIC-NOVO",SurgeryImportBatchAction.CREATED,"2026-10",at))
        repository.save(SurgeryChecklist("FIC-NOVO","2026-10","planilha","HH",createdAt = at,updatedAt = at))
        batches.finish(id, listOf(SurgeryImportBatchMonth("2026-10",1,1,0,0)))
        val listed = batches.list(10).single()
        assertEquals(listOf("outubro.xlsx",1,1,"2026-10"), listOf(listed.fileName,listed.created,listed.updated,listed.months.single().competence))
        assertEquals(listOf("2026-10" to "HH"), batches.items(id).filter { it.action == SurgeryImportBatchAction.UPDATED }.map { it.previousCompetence to it.previousSector })
        val undo = UndoSurgeryImportBatchUseCase(batches, repository, openPeriods, SurgeryAccessPolicy(current), audit, clock)
        val check = undo.execute(id, dry = true)
        assertEquals(listOf(1,1,0,0), check.let { listOf(it.deleted,it.restored,it.kept,it.gone) })
        // O registro anterior é lido do jsonb guardado no lote, igual ao original; o ensaio mostra o caminho de volta.
        assertEquals(original, batches.previous(id,"FIC-S1"))
        assertNull(batches.previous(id,"FIC-NOVO"))
        assertEquals(listOf(1,1), listOf(check.restoredChanges.total,check.deletedItems.total))
        assertTrue(check.restoredChanges.items.single().fields.any { it.key == "alergia" && it.before == "Sim" })
        undo.execute(id, dry = false)
        // A linha volta idêntica (inclusive updated_at com microssegundos, jsonb e colaboradores) e a nova some.
        assertEquals(before, snapshot(jdbc, "surgery_checklists"))
        assertEquals(original, repository.get("FIC-S1"))
        assertNotNull(batches.get(id, lock = false)!!.undoneAt)
    }

    @Test fun `apagar mes guarda copia jsonb e o lote passa a contar como ja nao existe`() {
        val (source, jdbc) = databaseAt35("v36_apagar")
        Flyway.configure().dataSource(source).load().migrate()
        val named = NamedParameterJdbcTemplate(source); val mapper = ObjectMapper()
        val repository = BirthPersistenceAdapter(named, mapper); val batches = BirthImportBatchPersistenceAdapter(named, mapper)
        val at = clock.instant().truncatedTo(ChronoUnit.MICROS)
        val id = UUID.randomUUID()
        batches.create(BirthImportBatch(id,"parto.xlsx",emptyList(),admin.id,admin.name,at))
        batches.record(id, BirthImportBatchItem("FIC-P2",BirthImportBatchAction.CREATED,"2026-10",at))
        repository.save(BirthChecklist("FIC-P2","2026-10","planilha",createdAt = at,updatedAt = at))
        batches.finish(id, listOf(BirthImportBatchMonth("2026-10",1,0,0,0)))
        val deleted = DeleteBirthMonthUseCase(repository, BirthMonthDeletionPersistenceAdapter(named), BirthAccessPolicy(current), audit, clock).execute("2026-10","2026-10")
        assertEquals(2, deleted.deleted)
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM birth_checklists", Int::class.java))
        val copy = jdbc.queryForMap("SELECT competence, deleted_count, jsonb_array_length(records) AS n, records->0->>'id' AS first, records->0->'details'->>'jejum' AS detail, deleted_by_name FROM birth_month_deletions WHERE id = ?", deleted.backupId)
        assertEquals(mapOf("competence" to "2026-10","deleted_count" to 2,"n" to 2,"first" to "FIC-P1","detail" to "8 horas","deleted_by_name" to admin.name), copy)
        val plan = UndoBirthImportBatchUseCase(batches, repository, BirthAccessPolicy(current), audit, clock).execute(id, dry = false)
        assertEquals(listOf(0,0,0,1), listOf(plan.deleted,plan.restored,plan.kept,plan.gone))
        // Cirurgia: copia só o setor escolhido.
        val surgery = SurgeryPersistenceAdapter(named, mapper)
        val result = DeleteSurgeryMonthUseCase(surgery, SurgeryMonthDeletionPersistenceAdapter(named), SurgeryAccessPolicy(current), audit, clock).execute("2026-10","HH","2026-10")
        assertEquals(2, result.deleted)
        assertEquals("HH", jdbc.queryForObject("SELECT sector FROM surgery_month_deletions WHERE id = ?", String::class.java, result.backupId))
        // Colunas ensinadas: grava, troca e esquece.
        val aliases = SurgeryColumnAliasPersistenceAdapter(named)
        aliases.save(SurgeryColumnAlias("27 ACESSO","acesso","27. Acesso",admin.id,admin.name,at))
        aliases.save(SurgeryColumnAlias("27 ACESSO","ignore","27. Acesso",admin.id,admin.name,at))
        assertEquals(listOf("ignore"), aliases.list().map { it.target })
        assertTrue(aliases.delete("27 ACESSO")); assertFalse(aliases.delete("27 ACESSO"))
        val birthAliases = BirthColumnAliasPersistenceAdapter(named)
        birthAliases.save(BirthColumnAlias("JEJUM OK","jejum","JEJUM OK?",null,"Sistema",at))
        assertEquals(listOf(at), birthAliases.list().map { it.taughtAt })
    }
}
