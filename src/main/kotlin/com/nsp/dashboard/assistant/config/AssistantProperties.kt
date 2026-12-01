package com.nsp.dashboard.assistant.config

import jakarta.validation.constraints.Min
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.validation.annotation.Validated
import java.time.Duration

/** As chaves e os modelos vêm de `nsp.ai` (os mesmos do Relatório IA); aqui só o que é do assistente. */
@Validated
@ConfigurationProperties("nsp.assistant")
class AssistantProperties {
    var provider: String = "openai,gemini"
    var timeout: Duration = Duration.ofSeconds(60)
    @field:Min(1) var maxRequestsPerUserPerHour: Int = 40
    var embeddingModel: String = "gemini-embedding-001"
    var embeddingDimensions: Int = 768
    val supportRequests = SupportRequests()

    /** `nsp.assistant.support-requests.enabled`: desligado, o chat volta a só sugerir falar com o NSP. */
    class SupportRequests { var enabled: Boolean = true }
}
