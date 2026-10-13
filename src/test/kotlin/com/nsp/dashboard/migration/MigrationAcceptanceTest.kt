package com.nsp.dashboard.migration

import com.nsp.dashboard.TestcontainersConfiguration
import com.nsp.dashboard.migration.config.MigrationRunner
import com.nsp.dashboard.migration.usecase.command.LoadMigrationUseCase
import com.nsp.dashboard.migration.usecase.port.MigrationSourcePort
import com.nsp.dashboard.identity.usecase.port.PasswordHasherPort
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID
import kotlin.test.*

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
@ActiveProfiles("migration")
class MigrationAcceptanceTest {
    @MockitoBean lateinit var runner: MigrationRunner
    @Autowired lateinit var load: LoadMigrationUseCase
    @Autowired lateinit var source: MigrationSourcePort
    @Autowired lateinit var jdbc: JdbcTemplate
    @Autowired lateinit var passwords: PasswordHasherPort
    @Autowired lateinit var mvc: MockMvc
    @TempDir lateinit var temporary: Path
    private val fixture = Path.of("src/test/resources/migration-fixture")
    private fun count(table: String) = jdbc.queryForObject("SELECT count(*) FROM $table", Int::class.java)!!
    @BeforeEach fun clean() {
        jdbc.execute("TRUNCATE audit_logs, users, sectors, classifications, professional_categories CASCADE")
    }
    private fun copy(): Path {
        Files.walk(fixture).use { stream -> stream.forEach { path ->
            val target = temporary.resolve(fixture.relativize(path))
            if (Files.isDirectory(path)) Files.createDirectories(target) else Files.copy(path, target)
        } }
        return temporary
    }
    @Test fun `carga completa preserva nulos e zero comprovadamente lancado`() {
        val result = load.execute(fixture, false)
        assertEquals(emptyList(), result.divergences); assertTrue(result.committed)
        assertEquals(2, count("sectors")); assertEquals(24, count("periods")); assertEquals(1, count("users"))
        for (table in listOf("compliance_indicators", "fall_risk_assessments", "pressure_injury_risk_assessments", "notification_totals", "self_notifications", "adverse_events", "notifications_by_classification", "notifications_by_description", "notifications_by_professional_category")) assertEquals(2, count(table), table)
        assertEquals(1, count("notification_growth_rates")); assertEquals(2, count("audit_logs"))
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM compliance_indicators WHERE fall_risk_assessment_admission IS NOT NULL OR pressure_injury_risk_assessment_admission IS NOT NULL", Int::class.java))
        assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM notifications_by_classification WHERE created_at IS NULL AND updated_at IS NULL", Int::class.java))
        assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM notification_totals WHERE total_quantity=0", Int::class.java))
    }
    @Test fun `segunda carga e idempotente incluindo auditoria`() {
        assertTrue(load.execute(fixture, false).committed)
        val result = load.execute(fixture, false)
        assertEquals(emptyList(), result.divergences)
        assertEquals(0, result.tables.values.sumOf { it.inserted }); assertEquals(2, count("audit_logs"))
        assertTrue(result.tables.values.sumOf { it.existing } > 0)
    }
    @Test fun `dry run nao grava nada`() {
        val result = load.execute(fixture)
        assertEquals(emptyList(), result.divergences); assertFalse(result.committed)
        assertTrue(result.tables.values.sumOf { it.inserted } > 0)
        for (table in listOf("sectors", "periods", "users", "audit_logs", "notification_totals")) assertEquals(0, count(table))
    }
    @Test fun `FK orfa aborta sem gravar nada`() {
        val dir = copy(); val file = dir.resolve("base/periods-por-setor.json")
        val archive = source.read(fixture)
        val id = archive.rows.first { it.table == "sectors" }.values["id"].toString()
        Files.writeString(file, Files.readString(file).replace(id, UUID.randomUUID().toString()))
        val result = load.execute(dir, false)
        assertTrue(result.divergences.isNotEmpty()); assertFalse(result.committed)
        assertEquals(0, count("sectors")); assertEquals(0, count("users")); assertEquals(0, count("audit_logs"))
    }
    @Test fun `senha inutilizavel nao autentica e imagem externa fica nula`() {
        assertTrue(load.execute(fixture, false).committed)
        val hash = jdbc.queryForObject("SELECT password_hash FROM users", String::class.java)!!
        assertFalse(passwords.matches("senha-ficticia", hash))
        assertNull(jdbc.queryForObject("SELECT profile_image_url FROM users", String::class.java))
        mvc.perform(post("/auth/login").contentType("application/json").content("""{"email":"pessoa@example.invalid","password":"senha-ficticia"}""")).andExpect(status().isUnauthorized)
    }
    @Test fun `ids e timestamps originais preservados e ids gerados sao v5`() {
        val archive = source.read(fixture)
        assertTrue(load.execute(fixture, false).committed)
        archive.rows.forEach { row ->
            val id = row.values["id"] as UUID
            assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM ${row.table} WHERE id=?", Int::class.java, id))
            row.values["created_at"]?.let { assertEquals(it, jdbc.queryForObject("SELECT created_at FROM ${row.table} WHERE id=?", java.sql.Timestamp::class.java, id)!!.toInstant()) }
            if (row.generatedId) assertEquals(5, id.version())
        }
    }
    @Test fun `conteudo diferente aborta inclusive insercoes anteriores`() {
        assertTrue(load.execute(fixture, false).committed)
        jdbc.update("UPDATE users SET name='Alteração fictícia'")
        val dir = copy()
        val sectorsFile = dir.resolve("base/sectors.json")
        val extra = """{"id":"${UUID.randomUUID()}","name":"Unidade fictícia adicional","active":true,"createdAt":null,"updatedAt":null}"""
        Files.writeString(sectorsFile, Files.readString(sectorsFile).trim().removeSuffix("]") + "," + extra + "]")
        val result = load.execute(dir, false)
        assertFalse(result.committed); assertTrue(result.divergences.any { it.contains("Conflito") })
        assertEquals(2, count("sectors")); assertEquals(2, count("audit_logs"))
    }
    @Test fun `catalogo de permissoes divergente aborta`() {
        val dir = copy(); val file = dir.resolve("base/role-MANAGER-permissions.json")
        Files.writeString(file, """{"data":[]}""")
        val result = load.execute(dir, false)
        assertTrue(result.divergences.any { it.contains("Permissões") })
        assertEquals(0, count("sectors"))
    }
}
