package com.nsp.dashboard.reporting.config

import jakarta.validation.Valid
import jakarta.validation.constraints.Min
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.validation.annotation.Validated
import java.time.Duration

@Validated
@ConfigurationProperties("nsp.ai")
class ReportingAiProperties {
    var provider: String = "gemini"
    var timeout: Duration = Duration.ofSeconds(45)
    @field:Min(1) var maxRequestsPerUserPerHour: Int = 12
    @field:Valid var gemini: Gemini = Gemini()
    @field:Valid var openai: OpenAi = OpenAi()
    class Gemini {
        var apiKey: String = ""
        var models: List<String> = listOf("gemini-flash-latest", "gemini-flash-lite-latest")
    }
    class OpenAi {
        var baseUrl: String = "https://api.openai.com/v1"
        var apiKey: String = ""
        var models: List<String> = listOf("gpt-4o-mini")
    }
}
