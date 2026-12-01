package com.nsp.dashboard.files.adapter.rest

import com.nsp.dashboard.files.adapter.rest.request.NotificationListChoicesRequest
import com.nsp.dashboard.files.adapter.rest.response.*
import com.nsp.dashboard.files.domain.CatalogOption
import com.nsp.dashboard.files.usecase.command.NotificationListImportResult
import com.nsp.dashboard.files.usecase.query.ListName
import com.nsp.dashboard.files.usecase.query.NotificationListChoices
import com.nsp.dashboard.files.usecase.query.NotificationListPreview

object NotificationListMapper {
    fun toChoices(r: NotificationListChoicesRequest?) = NotificationListChoices(r?.year, r?.units.orEmpty(), r?.categories.orEmpty(),
        r?.classifications.orEmpty(), r?.descriptions)
    private fun option(o: CatalogOption) = CatalogOptionResponse(o.id, o.name)
    private fun name(n: ListName) = NotificationListNameResponse(n.source, n.rows, n.target?.id, n.target?.name, n.chosen, n.skip, n.suggestions.map(::option))
    fun toResponse(p: NotificationListPreview) = NotificationListPreviewResponse(p.fileName, p.sheet, p.year, p.detectedYear, p.months, p.rows,
        p.units.map { NotificationListUnitResponse(it.source, it.rows, it.sector?.id, it.sector?.name, it.chosen, it.skip, it.candidates.map(::option),
            it.hint?.let(::option), it.months, it.self, it.currentTotal, it.currentMonths) },
        p.categories.map(::name), p.classifications.map(::name), p.descriptions, p.descriptionExamples, p.loadDescriptions, p.selfNotifications,
        p.toLoad, p.replacedRows, p.problems, p.warnings, p.sectors.map(::option), p.categoryCatalog.map(::option), p.classificationCatalog.map(::option))
    fun toResponse(r: NotificationListImportResult) = NotificationListImportResponse(r.year, r.months, r.units, r.notifications,
        r.kinds.map { NotificationListKindResponse(it.kind.name, it.created, it.updated, it.removed) }, r.batchId)
}
