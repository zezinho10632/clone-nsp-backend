package com.nsp.dashboard.birth

import com.nsp.dashboard.TestcontainersConfiguration
import com.nsp.dashboard.birth.adapter.persistence.BirthPersistenceAdapter
import com.nsp.dashboard.birth.adapter.rest.BirthMapper
import com.nsp.dashboard.birth.adapter.source.BirthMigrationJson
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
import tools.jackson.databind.ObjectMapper
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.*

@SpringBootTest(properties = ["nsp.ai.provider=none"])
@Import(TestcontainersConfiguration::class)
@ActiveProfiles("migration")
class BirthMigrationAcceptanceTest {
    @MockitoBean lateinit var runner: MigrationRunner
    @Autowired lateinit var load: LoadMigrationUseCase
    @Autowired lateinit var jdbc: JdbcTemplate
    @Autowired lateinit var mapper: ObjectMapper
    @TempDir lateinit var temporary: Path
    private val fixture = Path.of("src/test/resources/migration-fixture")
    @BeforeEach fun prepare() {
        jdbc.execute("TRUNCATE birth_checklists, surgery_checklists, audit_logs, users, sectors, classifications, professional_categories CASCADE")
        Files.walk(fixture).use { paths -> paths.forEach { source ->
            val target = temporary.resolve(fixture.relativize(source))
            if (Files.isDirectory(source)) Files.createDirectories(target) else Files.copy(source,target)
        } }
    }
    private fun write(responsible: String = "Responsável fictício 1") {
        Files.writeString(temporary.resolve("birth.json"),"""[{
            "id":"FICTICIO-P1","comp":"2026-04","origem":"planilha","linha":42,
            "parto":"2026-04-10","enviado":"10/04/2026 12:34:56","coleta":null,"responsavel":"$responsible",
            "answers":{"pulseira":"SIM","alergia":"SIM","risco_hpp":"MÉDIO RISCO"},
            "details":{"alergia":"Substância fictícia"},"multi":{"categorias":["ENFERMEIRA"]},"perda_ml":350.5,"perda_ic":1.2
        }]""")
    }
    @Test fun `arquivo opcional ausente nao impede carga`() {
        assertTrue(BirthMigrationJson.rows(temporary,mapper).isEmpty())
        val report = load.execute(temporary,false)
        assertTrue(report.committed,report.render()); assertTrue(report.divergences.isEmpty())
        assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM birth_checklists",Int::class.java))
    }
    @Test fun `upsert preserva historico enviado textual jsons medidas e nulos`() {
        write()
        val first = load.execute(temporary,false)
        assertTrue(first.committed,first.render()); assertEquals(1,first.tables["birth_checklists"]!!.inserted)
        val repo = BirthPersistenceAdapter(org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate(jdbc),mapper)
        val r = repo.get("FICTICIO-P1")!!
        assertNull(r.createdAt); assertNull(r.updatedAt); assertNull(r.collectionDate); assertNull(r.userId)
        assertEquals("10/04/2026 12:34:56",r.submittedAt); assertEquals(r.submittedAt,BirthMapper.detail(r).createdAt)
        assertEquals("2026-04-10",r.birthDate); assertEquals(42,r.row)
        assertEquals("SIM",r.answers["pulseira"]); assertEquals("Substância fictícia",r.details["alergia"])
        assertEquals(listOf("ENFERMEIRA"),r.multi["categorias"]); assertEquals(350.5,r.bloodLossMl); assertEquals(1.2,r.bloodLossIc)
        write("Responsável fictício 2")
        val second = load.execute(temporary,false)
        assertTrue(second.committed,second.render()); assertEquals(1,second.tables["birth_checklists"]!!.existing)
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM birth_checklists",Int::class.java))
        assertEquals("Responsável fictício 2",repo.get("FICTICIO-P1")!!.responsible)
    }
    @Test fun `dry run reverte parto junto com restante do acervo`() {
        write()
        val report = load.execute(temporary,true)
        assertTrue(report.divergences.isEmpty(),report.render()); assertFalse(report.committed)
        assertEquals(1,report.tables["birth_checklists"]!!.inserted)
        assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM birth_checklists",Int::class.java))
        assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM users",Int::class.java))
    }
    @Test fun `arquivo invalido reverte o acervo inteiro`() {
        Files.writeString(temporary.resolve("birth.json"),"{}")
        val report = load.execute(temporary,false)
        assertFalse(report.committed); assertTrue(report.divergences.any { it.contains("birth.json deve conter uma lista") })
        assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM users",Int::class.java))
    }
}
