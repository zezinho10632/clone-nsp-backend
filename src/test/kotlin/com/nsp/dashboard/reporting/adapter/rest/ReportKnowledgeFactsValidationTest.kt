package com.nsp.dashboard.reporting.adapter.rest

import com.nsp.dashboard.reporting.adapter.rest.request.ReportAnalysisRequest
import jakarta.validation.Validation
import org.junit.jupiter.api.Test
import tools.jackson.module.kotlin.jacksonObjectMapper
import kotlin.test.*

class ReportKnowledgeFactsValidationTest {
    private val mapper = jacksonObjectMapper()
    private fun validate(json: String?): Boolean = Validation.buildDefaultValidatorFactory().use { factory ->
        factory.validator.validate(ReportAnalysisRequest("UTI", "janeiro", 2025, json?.let(mapper::readTree))).isEmpty()
    }
    @Test fun `fatos devem ser objeto obrigatorio`() {
        assertFalse(validate(null)); assertFalse(validate("null")); assertFalse(validate("[]"))
        assertFalse(validate("42")); assertTrue(validate("{}"))
    }
    @Test fun `limite de tamanho conta bytes UTF8 do JSON serializado`() {
        assertTrue(validate("{\"text\":\"" + "a".repeat(48 * 1024 - 11) + "\"}"))
        assertFalse(validate("{\"text\":\"" + "a".repeat(48 * 1024 - 10) + "\"}"))
        assertFalse(validate("{\"text\":\"" + "á".repeat(25000) + "\"}"))
    }
    @Test fun `profundidade conta objetos e arrays com raiz no nivel um`() {
        fun nested(levels: Int) = "{\"x\":".repeat(levels) + "1" + "}".repeat(levels)
        assertTrue(validate(nested(8))); assertFalse(validate(nested(9)))
        assertTrue(validate("{\"x\":" + "[".repeat(7) + "1" + "]".repeat(7) + "}"))
        assertFalse(validate("{\"x\":" + "[".repeat(8) + "1" + "]".repeat(8) + "}"))
    }
}
