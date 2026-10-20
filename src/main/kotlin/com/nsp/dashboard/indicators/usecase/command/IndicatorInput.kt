package com.nsp.dashboard.indicators.usecase.command

import java.util.UUID

data class IndicatorInput(val periodId: UUID, val sectorId: UUID, val values: Map<String, Double?>)
enum class IndicatorItemStatus { CREATED, UPDATED, DUPLICATE, MONITORING_PRESERVED }
data class IndicatorBatchItem(val index: Int, val status: IndicatorItemStatus)
data class IndicatorBatchResult(val total: Int, val created: Int, val updated: Int, val duplicates: Int, val items: List<IndicatorBatchItem>)
