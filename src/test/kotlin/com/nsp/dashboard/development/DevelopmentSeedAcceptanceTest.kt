package com.nsp.dashboard.development

import com.nsp.dashboard.TestcontainersConfiguration
import com.nsp.dashboard.development.usecase.command.LoadDevelopmentSeedUseCase
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.test.context.ActiveProfiles
import org.springframework.jdbc.core.JdbcTemplate
import kotlin.test.*

@SpringBootTest
@Import(TestcontainersConfiguration::class)
@ActiveProfiles("dev")
class DevelopmentSeedAcceptanceTest {
    @Autowired lateinit var seed: LoadDevelopmentSeedUseCase
    @Autowired lateinit var jdbc: JdbcTemplate
    private val tables = listOf("sectors","periods","classifications","professional_categories","compliance_indicators","fall_risk_assessments",
        "pressure_injury_risk_assessments","notification_totals","self_notifications","adverse_events","notifications_by_classification","notifications_by_description","notifications_by_professional_category")
    private fun counts() = tables.associateWith { jdbc.queryForObject("SELECT count(*) FROM $it",Long::class.java)!! }
    @Test fun `seed de dev carrega dados ficticios e reexecucao preserva lancamentos`() {
        val before=counts(); assertEquals(30L,before["sectors"]); assertEquals(732L,before["periods"])
        assertTrue(before.values.all { it > 0 })
        jdbc.update("UPDATE compliance_indicators SET complete_wristband=17 WHERE id=(SELECT id FROM compliance_indicators LIMIT 1)")
        val id=jdbc.queryForObject("SELECT id FROM compliance_indicators WHERE complete_wristband=17 LIMIT 1",java.util.UUID::class.java)!!
        seed.execute(); seed.execute()
        assertEquals(before,counts()); assertEquals(17.0,jdbc.queryForObject("SELECT complete_wristband FROM compliance_indicators WHERE id=?",Double::class.java,id))
        assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM compliance_indicators WHERE fall_risk_assessment_admission IS NOT NULL OR pressure_injury_risk_assessment_admission IS NOT NULL",Int::class.java))
    }
}
