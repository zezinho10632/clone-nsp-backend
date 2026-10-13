package com.nsp.dashboard.notifications.domain

import java.time.Instant
import java.util.UUID
import java.time.temporal.ChronoUnit
import java.math.BigDecimal
import java.math.RoundingMode
import com.nsp.dashboard.shared.domain.DomainException

interface NotificationRecord {
    val id: UUID
    val periodId: UUID?
    val sectorId: UUID
    val year: Int?
    val createdBy: UUID?
    val createdAt: Instant?
    val updatedAt: Instant?
    fun values(): Map<String, Any>
}
class NotificationValidationException(field: String, message: String) : DomainException(
    "VALIDATION_ERROR", "Erro de validação", mapOf("fields" to listOf(mapOf("field" to field, "message" to message))),
)
// não observado: texto de conflito segue indicators; entidade atual segue contrato observado.
class DuplicateNotificationException(val conflictingResource: NotificationRecord) : RuntimeException("Recurso já existe")

object NotificationValues {
    fun validateLaunch(kind: NotificationKind, values: Map<String, Any>) {
        val fields = when (kind) {
            NotificationKind.TOTAL -> listOf("totalQuantity")
            NotificationKind.CLASSIFICATION -> listOf("classificationId", "quantity")
            NotificationKind.DESCRIPTION -> listOf("description", "descriptionQuantity")
            NotificationKind.PROFESSIONAL_CATEGORY -> listOf("professionalCategoryId", "quantity")
            NotificationKind.SELF -> listOf("notificationQuantity", "notificationPercentage")
            NotificationKind.ADVERSE -> listOf("quantityCases", "quantityNotifications")
            NotificationKind.GROWTH -> listOf("growthPercentage")
        }
        fields.forEach { if(it !in values) throw NotificationValidationException(it, "não deve ser nulo") }
        validate(values)
    }
    fun validate(values: Map<String, Any>) {
        values.forEach { (field, value) ->
            when {
                value is Int && value < 0 -> throw NotificationValidationException(field, "deve ser maior ou igual a zero")
                field == "description" && (value as String).isBlank() -> throw NotificationValidationException(field, "não deve estar em branco")
                value is Double && !value.isFinite() -> throw NotificationValidationException(field, "deve ser um número finito") // não observado
                field == "notificationPercentage" && (value as Double) > 100 -> throw NotificationValidationException(field, "deve ser menor ou igual a 100.0")
                field == "notificationPercentage" && (value as Double) < 0 -> throw NotificationValidationException(field, "deve ser maior ou igual a 0.0")
            }
        }
    }
    fun validateYear(year: Int) {
        if (year < 2000) throw NotificationValidationException("year", "deve ser maior ou igual a 2000")
        if (year > 2100) throw NotificationValidationException("year", "deve ser menor ou igual a 2100")
    }
    // não observado: descrição normalizada ignora caixa e espaços nas extremidades; preserva texto de resposta.
    fun normalize(description: String) = description.trim(' ').lowercase(java.util.Locale.ROOT)
    fun rounded(value: Double) = BigDecimal.valueOf(value).setScale(1, RoundingMode.HALF_UP).toDouble()
}
