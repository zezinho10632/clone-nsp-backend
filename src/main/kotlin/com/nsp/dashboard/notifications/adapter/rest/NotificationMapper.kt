package com.nsp.dashboard.notifications.adapter.rest

import com.nsp.dashboard.notifications.adapter.rest.request.*
import com.nsp.dashboard.notifications.adapter.rest.response.*
import com.nsp.dashboard.notifications.domain.*
import com.nsp.dashboard.notifications.usecase.command.*
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import org.springframework.stereotype.Component

@Component
class NotificationMapper(private val organization: OrganizationLookupPort) {
    fun toInput(r: CreateNotificationTotalRequest) = NotificationInput(r.sectorId, periodId = r.periodId, values = linkedMapOf<String, Any>("totalQuantity" to r.totalQuantity))
    fun toInput(r: UpdateNotificationTotalRequest): Map<String, Any> = linkedMapOf("totalQuantity" to r.totalQuantity).filterValues { it != null }.mapValues { it.value!! }
    fun toInput(r: CreateNotificationByClassificationRequest) = NotificationInput(r.sectorId, periodId = r.periodId, values = linkedMapOf<String, Any>("classificationId" to r.classificationId, "quantity" to r.quantity))
    fun toInput(r: UpdateNotificationByClassificationRequest): Map<String, Any> = linkedMapOf("classificationId" to r.classificationId, "quantity" to r.quantity).filterValues { it != null }.mapValues { it.value!! }
    fun toInput(r: CreateNotificationByDescriptionRequest) = NotificationInput(r.sectorId, periodId = r.periodId, values = linkedMapOf<String, Any>("description" to r.description, "descriptionQuantity" to r.descriptionQuantity))
    fun toInput(r: UpdateNotificationByDescriptionRequest): Map<String, Any> = linkedMapOf("description" to r.description, "descriptionQuantity" to r.descriptionQuantity).filterValues { it != null }.mapValues { it.value!! }
    fun toInput(r: CreateNotificationByProfessionalCategoryRequest) = NotificationInput(r.sectorId, periodId = r.periodId, values = linkedMapOf<String, Any>("professionalCategoryId" to r.professionalCategoryId, "quantity" to r.quantity))
    fun toInput(r: UpdateNotificationByProfessionalCategoryRequest): Map<String, Any> = linkedMapOf("professionalCategoryId" to r.professionalCategoryId, "quantity" to r.quantity).filterValues { it != null }.mapValues { it.value!! }
    fun toInput(r: CreateSelfNotificationRequest) = NotificationInput(r.sectorId, periodId = r.periodId, values = linkedMapOf<String, Any>("notificationQuantity" to r.notificationQuantity, "notificationPercentage" to r.notificationPercentage))
    fun toInput(r: UpdateSelfNotificationRequest): Map<String, Any> = linkedMapOf("notificationQuantity" to r.notificationQuantity, "notificationPercentage" to r.notificationPercentage).filterValues { it != null }.mapValues { it.value!! }
    fun toInput(r: CreateAdverseEventRequest) = NotificationInput(r.sectorId, periodId = r.periodId, values = linkedMapOf<String, Any>("quantityCases" to r.quantityCases, "quantityNotifications" to r.quantityNotifications))
    fun toInput(r: UpdateAdverseEventRequest): Map<String, Any> = linkedMapOf("quantityCases" to r.quantityCases, "quantityNotifications" to r.quantityNotifications).filterValues { it != null }.mapValues { it.value!! }
    fun toInput(r: CreateNotificationGrowthRateRequest) = NotificationInput(r.sectorId, year = r.year, values = linkedMapOf<String, Any>("growthPercentage" to r.growthPercentage))
    fun toInput(r: UpdateNotificationGrowthRateRequest): Map<String, Any> = linkedMapOf("growthPercentage" to r.growthPercentage).filterValues { it != null }.mapValues { it.value!! }
    fun toResponse(r: NotificationRecord): Any = when(r) {
        is NotificationTotal -> NotificationTotalResponse(r.id, r.periodId, r.sectorId, r.totalQuantity, r.createdBy, r.createdAt, r.updatedAt)
        is NotificationByClassification -> NotificationByClassificationResponse(r.id, r.periodId, r.sectorId, r.classificationId, organization.resolveClassification(r.classificationId).name, r.quantity, r.createdBy, r.createdAt, r.updatedAt)
        is NotificationByDescription -> NotificationByDescriptionResponse(r.id, r.periodId, r.sectorId, r.description, r.descriptionQuantity, r.createdBy, r.createdAt, r.updatedAt)
        is NotificationByProfessionalCategory -> NotificationByProfessionalCategoryResponse(r.id, r.periodId, r.sectorId, r.professionalCategoryId, organization.resolveProfessionalCategory(r.professionalCategoryId).name, r.quantity, r.createdBy, r.createdAt, r.updatedAt)
        is SelfNotification -> SelfNotificationResponse(r.id, r.periodId, r.sectorId, r.notificationQuantity, r.notificationPercentage, r.createdBy, r.createdAt, r.updatedAt)
        is AdverseEvent -> AdverseEventResponse(r.id, r.periodId, r.sectorId, r.quantityCases, r.quantityNotifications, r.createdAt, r.updatedAt)
        is NotificationGrowthRate -> NotificationGrowthRateResponse(r.id, r.sectorId, r.year, r.growthPercentage, r.createdBy, r.createdAt, r.updatedAt)
        else -> error("Tipo de notificação desconhecido")
    }
    fun toResponse(r: NotificationBatchResult) = NotificationBatchResponse(r.total, r.created, r.updated, r.duplicates, r.items.map { NotificationBatchItemResponse(it.index, it.status, toResponse(it.data)) })
    // Tipos explícitos preservam o JSON e permitem schemas concretos no OpenAPI.
    fun toNotificationTotalResponse(record: NotificationRecord): NotificationTotalResponse = toResponse(record) as NotificationTotalResponse
    fun toNotificationByClassificationResponse(record: NotificationRecord): NotificationByClassificationResponse = toResponse(record) as NotificationByClassificationResponse
    fun toNotificationByDescriptionResponse(record: NotificationRecord): NotificationByDescriptionResponse = toResponse(record) as NotificationByDescriptionResponse
    fun toNotificationByProfessionalCategoryResponse(record: NotificationRecord): NotificationByProfessionalCategoryResponse = toResponse(record) as NotificationByProfessionalCategoryResponse
    fun toSelfNotificationResponse(record: NotificationRecord): SelfNotificationResponse = toResponse(record) as SelfNotificationResponse
    fun toAdverseEventResponse(record: NotificationRecord): AdverseEventResponse = toResponse(record) as AdverseEventResponse
    fun toNotificationGrowthRateResponse(record: NotificationRecord): NotificationGrowthRateResponse = toResponse(record) as NotificationGrowthRateResponse

}
