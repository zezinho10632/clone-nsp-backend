package com.nsp.dashboard.notifications.adapter.rest

import com.nsp.dashboard.notifications.adapter.rest.request.*
import com.nsp.dashboard.notifications.domain.*
import com.nsp.dashboard.notifications.usecase.command.*
import com.nsp.dashboard.organization.usecase.port.*
import com.nsp.dashboard.shared.web.*
import io.mockk.*
import jakarta.validation.Validation
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.KotlinModule
import java.time.Instant
import java.util.UUID
import kotlin.test.*

class NotificationsRestContractTest {
    private val json = JsonMapper.builder().addModule(KotlinModule.Builder().build()).build()
    private val organization = mockk<OrganizationLookupPort>()
    private val mapper = NotificationMapper(organization)
    private val id = UUID.randomUUID()
    private val now = Instant.parse("2030-01-01T00:00:00Z")
    private val fields = listOf(
        mapOf<String, Any>("totalQuantity" to 42),
        mapOf<String, Any>("classificationId" to id, "quantity" to 3),
        mapOf<String, Any>("description" to "Evento Fictício", "descriptionQuantity" to 4),
        mapOf<String, Any>("professionalCategoryId" to id, "quantity" to 5),
        mapOf<String, Any>("notificationQuantity" to 6, "notificationPercentage" to 16.67),
        mapOf<String, Any>("quantityCases" to 7, "quantityNotifications" to 2),
        mapOf<String, Any>("growthPercentage" to -8.75),
    )
    private val createTypes = listOf(CreateNotificationTotalRequest::class.java, CreateNotificationByClassificationRequest::class.java, CreateNotificationByDescriptionRequest::class.java, CreateNotificationByProfessionalCategoryRequest::class.java, CreateSelfNotificationRequest::class.java, CreateAdverseEventRequest::class.java, CreateNotificationGrowthRateRequest::class.java)
    private val patchTypes = listOf(UpdateNotificationTotalRequest::class.java, UpdateNotificationByClassificationRequest::class.java, UpdateNotificationByDescriptionRequest::class.java, UpdateNotificationByProfessionalCategoryRequest::class.java, UpdateSelfNotificationRequest::class.java, UpdateAdverseEventRequest::class.java, UpdateNotificationGrowthRateRequest::class.java)
    private val batchTypes = listOf(NotificationTotalBatchRequest::class.java, NotificationByClassificationBatchRequest::class.java, NotificationByDescriptionBatchRequest::class.java, NotificationByProfessionalCategoryBatchRequest::class.java, SelfNotificationBatchRequest::class.java, AdverseEventBatchRequest::class.java, NotificationGrowthRateBatchRequest::class.java)
    private fun input(i: Int): Map<String, Any?> = (if(i == 6) mapOf("sectorId" to id, "year" to 2030) else mapOf("periodId" to id, "sectorId" to id)) + fields[i]
    private fun record(i: Int) = NotificationRecords.create(NotificationKind.entries[i], if(i == 6) null else id, id, if(i == 6) 2030 else null, fields[i], null, now)
    private fun setupNames() {
        every { organization.resolveClassification(id) } returns ClassificationReference(id, "Classificação Fictícia", true)
        every { organization.resolveProfessionalCategory(id) } returns ProfessionalCategoryReference(id, "Categoria Fictícia", true)
    }
    @Test fun `respostas ordenadas nomes reais arredondamento e omissao do autor adverso`() {
        setupNames()
        val responseFields = listOf(listOf("totalQuantity"), listOf("classificationId", "classificationName", "classificationQuantity"), listOf("description", "descriptionQuantity"), listOf("professionalCategoryId", "professionalCategory", "professionalQuantity"), listOf("notificationQuantity", "notificationPercentage"), listOf("quantityCases", "quantityNotifications"), listOf("growthPercentage"))
        for(i in fields.indices) {
            val response = json.readValue(json.writeValueAsString(mapper.toResponse(record(i))), Map::class.java)
            val prefix = if(i == 6) listOf("id", "sectorId", "year") else listOf("id", "periodId", "sectorId")
            val suffix = if(i == 5) listOf("createdAt", "updatedAt") else listOf("createdBy", "createdAt", "updatedAt")
            assertEquals(prefix + responseFields[i] + suffix, response.keys.toList())
            assertEquals("2030-01-01T00:00:00Z", response["createdAt"])
            assertFalse(response.containsKey("quantity")); assertNull(response["createdBy"])
            if(i == 4) assertEquals(16.7, response["notificationPercentage"])
            if(i == 6) assertEquals(-8.75, response["growthPercentage"])
        }
    }
    @Test fun `todos campos obrigatorios ausentes ou null falham inclusive ano e quantidades`() {
        for(i in createTypes.indices) for(field in input(i).keys) for(body in listOf(input(i) - field, input(i) + (field to null))) {
            assertFailsWith<tools.jackson.core.JacksonException>("Campo $field de ${createTypes[i].simpleName}") { json.readValue(json.writeValueAsString(body), createTypes[i]) }
        }
    }
    @Test fun `quantidades e anos rejeitam decimal texto e overflow sem truncar`() {
        for(i in createTypes.indices) for(field in input(i).filterValues { it is Int }.keys) for(value in listOf<Any>(1.5, "3", 2147483648L)) {
            assertFailsWith<tools.jackson.core.JacksonException> { json.readValue(json.writeValueAsString(input(i) + (field to value)), createTypes[i]) }
        }
    }
    @Test fun `validacao de quantidade em POST PATCH batch conserva mensagem observada`() {
        Validation.buildDefaultValidatorFactory().use { factory ->
            for(i in createTypes.indices) for(field in fields[i].filterValues { it is Int }.keys) {
                val create = json.readValue(json.writeValueAsString(input(i) + (field to -1)), createTypes[i])
                val patch = json.readValue(json.writeValueAsString(mapOf(field to -1)), patchTypes[i])
                val batch = json.readValue(json.writeValueAsString(mapOf("items" to listOf(input(i) + (field to -1)))), batchTypes[i])
                for(request in listOf(create, patch, batch)) {
                    val violation = factory.validator.validate(request).single()
                    assertTrue(violation.propertyPath.toString().endsWith(field)); assertEquals("deve ser maior ou igual a zero", violation.message)
                }
            }
        }
    }
    @Test fun `descricao branca tambem invalida em PATCH e batch`() {
        Validation.buildDefaultValidatorFactory().use { factory ->
            for(value in listOf("", " ", "\t\n")) {
                val patch = json.readValue(json.writeValueAsString(mapOf("description" to value)), UpdateNotificationByDescriptionRequest::class.java)
                val batch = json.readValue(json.writeValueAsString(mapOf("items" to listOf(input(2) + ("description" to value)))), NotificationByDescriptionBatchRequest::class.java)
                for(request in listOf(patch,batch)) assertEquals("não deve estar em branco", factory.validator.validate(request).single().message)
            }
            assertTrue(factory.validator.validate(UpdateNotificationByDescriptionRequest()).isEmpty())
        }
    }
    @Test fun `lote tem entidade em cada item incluindo DUPLICATE`() {
        val r = record(0)
        val batch = NotificationBatchResult(3, 1, 1, 1, NotificationItemStatus.entries.mapIndexed { index, status -> NotificationBatchItem(index,status,r) })
        val response = json.readValue(json.writeValueAsString(mapper.toResponse(batch)), Map::class.java)
        assertEquals(listOf("total", "created", "updated", "duplicates", "items"), response.keys.toList())
        for(item in response["items"] as List<*>) {
            val it = item as Map<*, *>; assertEquals(listOf("index", "status", "data", "message"), it.keys.toList())
            assertEquals(42, (it["data"] as Map<*, *>)["totalQuantity"]); assertNull(it["message"])
        }
    }
    @Test fun `adapter traduz conflito e validacao com entidade no envelope`() {
        val create = mockk<CreateNotificationUseCase>()
        val controller = NotificationTotalController(create, mockk(), mockk(), mockk(), mockk(), mapper, mockk())
        val mvc = MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(NotificationExceptionHandler(mapper), GlobalExceptionHandler()).build()
        every { create.execute(any(),any()) } throws DuplicateNotificationException(record(0))
        val r = mvc.perform(post("/notifications/totals").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(input(0)))).andReturn()
        assertEquals(409, r.response.status)
        val error = json.readValue(r.response.contentAsString,Map::class.java)["error"] as Map<*, *>
        assertEquals("DUPLICATE_RESOURCE", error["code"])
        assertEquals(42, (((error["details"] as Map<*, *>)["conflictingResource"]) as Map<*, *>)["totalQuantity"])
        every { create.execute(any(),any()) } throws NotificationValidationException("sectorId", "Setor deve ser o setor do período")
        val bad = mvc.perform(post("/notifications/totals").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(input(0)))).andReturn()
        assertEquals(400, bad.response.status)
    }
}
