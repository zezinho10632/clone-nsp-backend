package com.nsp.dashboard.assistant

import com.nsp.dashboard.assistant.adapter.data.SystemDataTools
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.authorization.AuthenticatedUser
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.indicators.domain.IndicatorKind
import com.nsp.dashboard.indicators.usecase.query.ListRiskSumIssuesQuery
import com.nsp.dashboard.indicators.usecase.query.RiskSumIssue
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import java.util.UUID
import tools.jackson.databind.json.JsonMapper
import kotlin.test.*

class SystemDataToolsTest {
    private val current = mockk<CurrentUserProvider>()
    private val riskSums = mockk<ListRiskSumIssuesQuery>()
    private val data = SystemDataTools(current, JsonMapper.builder().build(), mockk(), mockk(), mockk(), mockk(), mockk(), mockk(), mockk(), riskSums)
    private fun user(vararg permissions: String) = AuthenticatedUser(UUID.randomUUID(), "ficticio@exemplo.test", "Pessoa Fictícia", Role.ADMIN, permissions.toSet())
    private val issue = RiskSumIssue(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "Setor Fictício", 2030, 4, 110.0)

    @Test fun `riscos que nao fecham entende queda LP e lesao por pressao e respeita o acesso`() {
        every { riskSums.execute(IndicatorKind.FALL_RISK) } returns listOf(issue)
        every { riskSums.execute(IndicatorKind.PRESSURE_INJURY) } returns emptyList()
        every { current.require() } returns user("FALL_RISK_INDICATOR_VIEW", "PRESSURE_INJURY_INDICATOR_VIEW")
        val fall = data.run("riscos_que_nao_fecham", """{"tipo":"Queda"}""")
        assertTrue("\"queda\":{\"total\":1" in fall && "2030-04" in fall && "\"lp\"" !in fall, fall)
        assertTrue("\"lp\":{\"total\":0" in data.run("riscos_que_nao_fecham", """{"tipo":"lesão por pressão"}"""))
        assertTrue("\"queda\"" in data.run("riscos_que_nao_fecham", """{"tipo":"risco"}""").let { it.substring(0, it.indexOf("\"lp\"")) })
        every { current.require() } returns user("PRESSURE_INJURY_INDICATOR_VIEW")
        assertTrue("\"queda\"" !in data.run("riscos_que_nao_fecham", "{}"))
        assertTrue(data.run("riscos_que_nao_fecham", """{"tipo":"queda"}""").startsWith("Sem acesso"))
    }
}
