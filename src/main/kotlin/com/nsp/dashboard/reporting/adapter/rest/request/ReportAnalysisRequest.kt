package com.nsp.dashboard.reporting.adapter.rest.request

import jakarta.validation.constraints.*
import io.swagger.v3.oas.annotations.media.Schema
import tools.jackson.databind.JsonNode

data class ReportAnalysisRequest(
    @field:NotBlank @field:Size(min = 1, max = 120) val sectorName: String = "",
    @field:NotBlank @field:Size(min = 1, max = 80) val periodLabel: String = "",
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    @field:Min(2000) @field:Max(2100) val comparisonYear: Int = 0,
    @field:Schema(type = "object", implementation = Any::class, additionalProperties = Schema.AdditionalPropertiesValue.TRUE,
        requiredMode = Schema.RequiredMode.REQUIRED, description = "Objeto livre; até 48 KiB serializados em UTF-8; profundidade máxima 8 (raiz = 1).")
    @field:NotNull @field:ValidReportFacts val facts: JsonNode? = null,
)
