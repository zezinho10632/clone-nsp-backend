package com.nsp.dashboard.notifications.domain

import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.UUID
import kotlin.test.*

class NotificationsDomainTest {
    private val id = UUID.randomUUID()
    private val now = Instant.parse("2030-01-01T00:00:00Z")
    @Test fun `todas as quantidades rejeitam negativos e aceitam zero`() {
        for (field in listOf("totalQuantity", "quantity", "descriptionQuantity", "notificationQuantity", "quantityCases", "quantityNotifications")) {
            val error = assertFailsWith<NotificationValidationException> { NotificationValues.validate(mapOf(field to -1)) }
            assertEquals("VALIDATION_ERROR", error.code)
            NotificationValues.validate(mapOf(field to 0))
        }
    }
    @Test fun `descricao em branco e percentuais fora da faixa sao invalidos`() {
        for (s in listOf("", " ", "\t\n")) assertFailsWith<NotificationValidationException> { NotificationValues.validate(mapOf("description" to s)) }
        for (v in listOf(-0.01, 100.01, Double.NaN, Double.POSITIVE_INFINITY)) assertFailsWith<NotificationValidationException> { NotificationValues.validate(mapOf("notificationPercentage" to v)) }
        NotificationValues.validate(mapOf("notificationPercentage" to 0.0))
        NotificationValues.validate(mapOf("notificationPercentage" to 100.0))
    }
    @Test fun `percentual recebido arredonda uma casa sem recalcular quantidade`() {
        val r = NotificationRecords.create(NotificationKind.SELF, id, id, null, mapOf("notificationQuantity" to 10, "notificationPercentage" to 16.67), id, now) as SelfNotification
        assertEquals(16.7, r.notificationPercentage)
        val edited = NotificationRecords.overwrite(NotificationKind.SELF, r, mapOf("notificationQuantity" to 1), now.plusSeconds(1)) as SelfNotification
        assertEquals(16.7, edited.notificationPercentage)
        assertEquals(r.id, edited.id); assertEquals(r.createdAt, edited.createdAt); assertEquals(r.createdBy, edited.createdBy)
    }
    @Test fun `crescimento e entrada anual aceita negativos e valida ano`() {
        val r = NotificationRecords.create(NotificationKind.GROWTH, null, id, 2030, mapOf("growthPercentage" to -8.75), id, now) as NotificationGrowthRate
        assertNull(r.periodId); assertEquals(-8.75, r.growthPercentage)
        for (year in listOf(1999, 2101)) assertFailsWith<NotificationValidationException> { NotificationValues.validateYear(year) }
        for (year in listOf(2000, 2100)) NotificationValues.validateYear(year)
        assertFailsWith<NotificationValidationException> { NotificationValues.validate(mapOf("growthPercentage" to Double.NEGATIVE_INFINITY)) }
    }
    @Test fun `normalizacao conserva acentos e espacos internos`() {
        assertEquals("evento fictício", NotificationValues.normalize("  EVENTO FICTÍCIO  "))
        assertNotEquals(NotificationValues.normalize("A B"), NotificationValues.normalize("A  B"))
    }
}
