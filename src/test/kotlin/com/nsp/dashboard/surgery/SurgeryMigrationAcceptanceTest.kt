package com.nsp.dashboard.surgery

import com.nsp.dashboard.TestcontainersConfiguration
import com.nsp.dashboard.migration.config.MigrationRunner
import com.nsp.dashboard.migration.usecase.command.LoadMigrationUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.bean.override.mockito.MockitoBean
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.*

@SpringBootTest(properties = ["nsp.ai.provider=none"])
@Import(TestcontainersConfiguration::class)
@ActiveProfiles("migration")
class SurgeryMigrationAcceptanceTest {
    @MockitoBean lateinit var runner: MigrationRunner
    @Autowired lateinit var load: LoadMigrationUseCase
    @Autowired lateinit var jdbc: JdbcTemplate
    @TempDir lateinit var temporary: Path
    private val fixture = Path.of("src/test/resources/migration-fixture")
    @BeforeEach fun prepare() {
        jdbc.execute("TRUNCATE surgery_checklists, audit_logs, users, sectors, classifications, professional_categories CASCADE")
        Files.walk(fixture).use { paths -> paths.forEach { source ->
            val target = temporary.resolve(fixture.relativize(source))
            if (Files.isDirectory(source)) Files.createDirectories(target) else Files.copy(source,target)
        } }
    }
    private fun write(unit: String = "1B") {
        // Entirely synthetic. The hospital spreadsheet is never opened by this test.
        Files.writeString(temporary.resolve("surgery.json"),"""[{
            "id":"FICTICIO-S1","comp":"2026-02","origem":"planilha","linha":42,"aba":"FICTICIA",
            "setor":null,"unidade":"$unit","admissao":null,"coleta":"2026-02-06","procedimento":null,
            "answers":{"nome":"SIM","vad":"NÃO","vad_equip":"NÃO"},
            "datas_invalidas":{"procedimento":"data fictícia inválida"}
        }]""")
    }
    @Test fun `arquivo opcional ausente nao impede carga`() {
        val report = load.execute(temporary,false)
        assertTrue(report.committed,report.render()); assertTrue(report.divergences.isEmpty())
        assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM surgery_checklists",Int::class.java))
    }
    @Test fun `upsert preserva id string datas invalidas respostas historicas e nulos`() {
        write()
        val first = load.execute(temporary,false)
        assertTrue(first.committed,first.render()); assertEquals(1,first.tables["surgery_checklists"]!!.inserted)
        assertNull(jdbc.queryForObject("SELECT procedure_date FROM surgery_checklists WHERE id='FICTICIO-S1'",java.sql.Date::class.java))
        assertNull(jdbc.queryForObject("SELECT created_at FROM surgery_checklists WHERE id='FICTICIO-S1'",java.sql.Timestamp::class.java))
        assertEquals("NÃO",jdbc.queryForObject("SELECT answers->>'vad_equip' FROM surgery_checklists WHERE id='FICTICIO-S1'",String::class.java))
        assertEquals("data fictícia inválida",jdbc.queryForObject("SELECT invalid_dates->>'procedimento' FROM surgery_checklists WHERE id='FICTICIO-S1'",String::class.java))
        write("1C")
        val second = load.execute(temporary,false)
        assertTrue(second.committed,second.render()); assertEquals(1,second.tables["surgery_checklists"]!!.existing)
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM surgery_checklists",Int::class.java))
        assertEquals("1C",jdbc.queryForObject("SELECT unit FROM surgery_checklists WHERE id='FICTICIO-S1'",String::class.java))
        assertEquals(42,jdbc.queryForObject("SELECT sheet_row FROM surgery_checklists WHERE id='FICTICIO-S1'",Int::class.java))
    }
    @Test fun `dry run reverte cirurgia junto com restante do acervo`() {
        write()
        val report = load.execute(temporary,true)
        assertTrue(report.divergences.isEmpty(),report.render()); assertFalse(report.committed)
        assertEquals(1,report.tables["surgery_checklists"]!!.inserted)
        assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM surgery_checklists",Int::class.java))
    }
}
