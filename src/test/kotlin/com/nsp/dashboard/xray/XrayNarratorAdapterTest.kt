package com.nsp.dashboard.xray

import com.nsp.dashboard.reporting.usecase.port.*
import com.nsp.dashboard.xray.adapter.ai.ReportingXrayNarratorAdapter
import com.nsp.dashboard.xray.usecase.port.XrayNarration
import org.junit.jupiter.api.Test
import kotlin.test.*

class XrayNarratorAdapterTest {
    @Test fun `delega a porta publica sem chamar SDK e preserva estados do provedor`() {
        var prompt=""
        for((source,expected) in listOf(NarrationOutcome.Disabled to XrayNarration.Disabled,NarrationOutcome.RateLimited to XrayNarration.RateLimited,NarrationOutcome.Failed("segredo ficticio") to XrayNarration.Failed,NarrationOutcome.Written("{}","gemini","ficticio") to XrayNarration.Written("{}","ficticio"))) {
            val adapter=ReportingXrayNarratorAdapter(ReportNarratorPort { request -> prompt=request.userPrompt; source })
            assertEquals(expected,adapter.narrate("Somente dados fictícios")); assertEquals("Somente dados fictícios",prompt)
        }
    }
}
