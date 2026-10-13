package com.nsp.dashboard.organization.adapter.rest

import com.nsp.dashboard.organization.adapter.rest.request.*
import jakarta.validation.Validation
import org.junit.jupiter.api.Test
import java.util.UUID
import kotlin.test.*

class OrganizationRequestValidationTest {
    @Test fun `nomes possuem limites e mensagens iguais em todos cadastros`() {
        Validation.buildDefaultValidatorFactory().use { factory ->
            val v = factory.validator
            for (name in listOf("", "   ", "n".repeat(121))) {
                val requests = listOf(CreateSectorRequest(name), CreateClassificationRequest(name), CreateProfessionalCategoryRequest(name), UpdateSectorRequest(name), UpdateClassificationRequest(name), UpdateProfessionalCategoryRequest(name))
                for (r in requests) {
                    val violations = v.validate(r)
                    assertEquals(setOf("name"), violations.map { it.propertyPath.toString() }.toSet())
                    assertEquals(setOf("nome deve ter entre 1 e 120 caracteres"), violations.map { it.message }.toSet())
                }
            }
            for (name in listOf("n", "n".repeat(120))) assertTrue(v.validate(CreateSectorRequest(name)).isEmpty())
            assertTrue(v.validate(UpdateSectorRequest()).isEmpty())
        }
    }
    @Test fun `lote valida cardinalidade todos os anos e intervalo de meses`() {
        Validation.buildDefaultValidatorFactory().use { factory ->
            val v = factory.validator
            fun r(years: List<Int> = listOf(2030), ids: List<UUID> = listOf(UUID.randomUUID()), start: Int = 1, end: Int = 12) = CreatePeriodsRequest(years, ids, start, end)
            assertTrue(v.validate(r()).isEmpty())
            assertTrue(v.validate(r(listOf(2000, 2100))).isEmpty())
            for (years in listOf(emptyList(), (2030..2035).toList())) {
                assertEquals(setOf("Informe entre 1 e 5 anos"), v.validate(r(years)).map { it.message }.toSet())
            }
            for (years in listOf(listOf(1999), listOf(2030, 2101))) {
                val violations = v.validate(r(years))
                assertEquals(setOf("years"), violations.map { it.propertyPath.toString() }.toSet())
                assertEquals(setOf("ano deve estar entre 2000 e 2100"), violations.map { it.message }.toSet())
            }
            assertTrue(v.validate(r(ids = emptyList())).isNotEmpty())
            assertTrue(v.validate(r(start = 0)).isNotEmpty())
            assertTrue(v.validate(r(end = 13)).isNotEmpty())
            assertTrue(v.validate(r(start = 6, end = 5)).isNotEmpty())
        }
    }
    @Test fun `status e string validada para rejeitar VALIDATED com mensagem observada`() {
        Validation.buildDefaultValidatorFactory().use { factory ->
            val v = factory.validator
            for (status in listOf("OPEN", "CLOSED")) assertTrue(v.validate(UpdatePeriodStatusRequest(status)).isEmpty())
            for (status in listOf("VALIDATED", "INVALIDO", "", "open")) {
                val violations = v.validate(UpdatePeriodStatusRequest(status))
                assertEquals(setOf("status"), violations.map { it.propertyPath.toString() }.toSet())
                assertEquals(setOf("Status deve ser OPEN ou CLOSED"), violations.map { it.message }.toSet())
            }
        }
    }
}
