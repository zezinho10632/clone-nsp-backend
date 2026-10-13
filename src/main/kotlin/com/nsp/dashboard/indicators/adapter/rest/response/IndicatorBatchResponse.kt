package com.nsp.dashboard.indicators.adapter.rest.response

import com.fasterxml.jackson.annotation.JsonPropertyOrder
import com.nsp.dashboard.indicators.usecase.command.IndicatorItemStatus

@JsonPropertyOrder("total", "created", "updated", "duplicates", "items")
data class IndicatorBatchResponse(val total: Int, val created: Int, val updated: Int, val duplicates: Int, val items: List<IndicatorBatchItemResponse>)

@JsonPropertyOrder("index", "status", "data", "message")
data class IndicatorBatchItemResponse(val index: Int, val status: IndicatorItemStatus, val data: Any? = null, val message: String? = null)
