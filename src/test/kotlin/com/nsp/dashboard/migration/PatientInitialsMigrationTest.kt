package com.nsp.dashboard.migration

import com.nsp.dashboard.shared.domain.PatientInitials
import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Test
import org.springframework.core.io.ClassPathResource
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.springframework.jdbc.datasource.init.ScriptUtils
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertEquals

@Testcontainers
class PatientInitialsMigrationTest {
    companion object {
        @Container @JvmStatic val postgres = PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"))
    }
    @Test fun `V20 converte todo inventario preserva autores e roda uma vez pelo Flyway`() {
        val source = DriverManagerDataSource(postgres.jdbcUrl, postgres.username, postgres.password)
        Flyway.configure().dataSource(source).target("19").load().migrate()
        source.connection.use { ScriptUtils.executeSqlScript(it, ClassPathResource("patient-initials-fixture.sql")) }
        val jdbc = JdbcTemplate(source)
        val countSql = Files.readString(Path.of("scripts/contar-iniciais-paciente.sql"))
        assertEquals(listOf(1L,1L,1L,1L,1L,1L), jdbc.query(countSql) { rs, _ -> rs.getLong(2) })
        val originals = listOf("monitoring_entries", "monitoring_fixes", "surgery_checklists", "birth_checklists", "audit_logs")
            .associateWith { table -> jdbc.queryForMap("SELECT coalesce(jsonb_object_agg(id, (to_jsonb(t) - 'screen_edited_at')), '{}'::jsonb)::text AS snapshot FROM $table t")["snapshot"] }
        Flyway.configure().dataSource(source).load().migrate()
        run {
            assertEquals("ACE", jdbc.queryForObject("SELECT payload #>> '{data,name}' FROM monitoring_entries WHERE payload #>> '{data,kind}'='patient'", String::class.java))
            assertEquals("Autora Fictícia", jdbc.queryForObject("SELECT payload #>> '{createdBy,name}' FROM monitoring_entries WHERE payload #>> '{data,kind}'='patient'", String::class.java))
            assertEquals("Gestora Fictícia", jdbc.queryForObject("SELECT payload #>> '{updatedBy,name}' FROM monitoring_entries WHERE payload #>> '{data,kind}'='patient'", String::class.java))
            assertEquals(mapOf("patient" to "DB", "before" to "ACE", "after" to "DB", "author" to "Gestora Fictícia"), jdbc.queryForMap("SELECT payload->>'patient' patient,payload->>'before' before,payload->>'after' after,payload->>'userName' author FROM monitoring_fixes WHERE payload->>'field'='name'"))
            for ((table, initials) in listOf("surgery_checklists" to "M", "birth_checklists" to "MR")) {
                assertEquals(initials, jdbc.queryForObject("SELECT initials FROM $table", String::class.java))
                assertEquals("Autora Fictícia", jdbc.queryForObject("SELECT created_by_name FROM $table", String::class.java))
                assertEquals("Gestora Fictícia", jdbc.queryForObject("SELECT updated_by_name FROM $table", String::class.java))
            }
            assertEquals("Responsável Fictícia", jdbc.queryForObject("SELECT responsible FROM birth_checklists", String::class.java))
            assertEquals(originals.getValue("audit_logs"), jdbc.queryForMap("SELECT jsonb_object_agg(id,(to_jsonb(t) - 'screen_edited_at'))::text AS snapshot FROM audit_logs t WHERE user_email <> 'sistema'")["snapshot"]) // a V24 acrescenta uma entrada do sistema
            assertEquals("Observação · ENFERMEIRO", jdbc.queryForObject("SELECT payload->>'patient' FROM monitoring_fixes WHERE payload->>'field'='professional'", String::class.java))
            assertEquals("ENFERMEIRO", jdbc.queryForObject("SELECT payload->>'before' FROM monitoring_fixes WHERE payload->>'field'='professional'", String::class.java))
            // O contador mede conversão bruta; iniciais concatenadas também mudariam numa segunda conversão.
            assertEquals(listOf(1L,1L,1L,1L,1L,0L), jdbc.query(countSql) { rs, _ -> rs.getLong(2) })
            val after = originals.keys.associateWith { table -> jdbc.queryForObject("SELECT jsonb_object_agg(id,(to_jsonb(t) - 'screen_edited_at'))::text FROM $table t", String::class.java) }
            // Flyway não reaplica a V20: conserva as iniciais já convertidas.
            Flyway.configure().dataSource(source).load().migrate()
            after.forEach { (table, snapshot) -> assertEquals(snapshot, jdbc.queryForObject("SELECT jsonb_object_agg(id,(to_jsonb(t) - 'screen_edited_at'))::text FROM $table t", String::class.java)) }
        }
        for (name in listOf("JOAO DA SILVA SANTOS", "Ana e Maria Souza", "Ágata, de Çedro-dos Élios", "MARIA", "JOAO", "MR", "M R", "M.R.", "D.E.", "Dora Ester", "de", "", " ... ")) {
            val sql = jdbc.queryForObject("SELECT patient_initials(?)", String::class.java, name)
            assertEquals(PatientInitials.of(name), sql, name)
        }
    }
}
