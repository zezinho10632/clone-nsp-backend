package com.nsp.dashboard.files.adapter.rest.response

import java.util.UUID

data class CatalogOptionResponse(val id: UUID, val name: String)
data class NotificationListUnitResponse(val source: String, val rows: Int, val sectorId: UUID?, val sectorName: String?, val chosen: Boolean, val skip: Boolean,
    val candidates: List<CatalogOptionResponse>, val hint: CatalogOptionResponse?, val months: Map<Int, Int>, val selfNotifications: Int,
    val currentTotal: Int?, val currentMonths: Int)
data class NotificationListNameResponse(val source: String, val rows: Int, val targetId: UUID?, val targetName: String?, val chosen: Boolean, val skip: Boolean,
    val suggestions: List<CatalogOptionResponse>)
data class NotificationListPreviewResponse(
    val fileName: String, val sheet: String, val year: Int?, val detectedYear: Int?, val months: List<Int>, val rows: Int,
    val units: List<NotificationListUnitResponse>, val categories: List<NotificationListNameResponse>, val classifications: List<NotificationListNameResponse>,
    val descriptions: Int, val descriptionExamples: List<String>, val loadDescriptions: Boolean?, val selfNotifications: Boolean,
    val toLoad: Int, val replacedRows: Int, val problems: List<String>, val warnings: List<String>,
    val sectors: List<CatalogOptionResponse>, val categoryCatalog: List<CatalogOptionResponse>, val classificationCatalog: List<CatalogOptionResponse>,
)
data class NotificationListKindResponse(val kind: String, val created: Int, val updated: Int, val removed: Int)
data class NotificationListImportResponse(val year: Int, val months: List<Int>, val units: Int, val notifications: Int, val kinds: List<NotificationListKindResponse>, val batchId: java.util.UUID? = null)
