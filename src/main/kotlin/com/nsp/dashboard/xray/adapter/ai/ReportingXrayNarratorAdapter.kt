package com.nsp.dashboard.xray.adapter.ai

import com.nsp.dashboard.reporting.usecase.port.NarrationOutcome
import com.nsp.dashboard.reporting.usecase.port.NarrationRequest
import com.nsp.dashboard.reporting.usecase.port.ReportNarratorPort
import com.nsp.dashboard.xray.usecase.port.*
import org.springframework.stereotype.Component

/** Integração com a porta pública do narrador existente; credenciais e SDK continuam no reporting. */
@Component
class ReportingXrayNarratorAdapter(private val narrator: ReportNarratorPort) : XrayNarratorPort {
    override fun narrate(prompt: String): XrayNarration = when (val result = narrator.narrate(NarrationRequest("Responda APENAS com o JSON solicitado no pedido.", prompt))) {
        NarrationOutcome.Disabled -> XrayNarration.Disabled
        NarrationOutcome.RateLimited -> XrayNarration.RateLimited
        is NarrationOutcome.Failed -> XrayNarration.Failed
        is NarrationOutcome.Written -> XrayNarration.Written(result.json, result.model)
    }
}
