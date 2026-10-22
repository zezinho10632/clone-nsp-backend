package com.nsp.dashboard.monitoring.usecase.query

import java.time.LocalDateTime
import java.time.YearMonth

/** Modelo de leitura independente de HTTP e POI. Percentuais são frações (0 a 1). */
enum class MonitoringWorkbookFormat { TEXT, NUMBER, DATE, DATE_TIME, PERCENT }
data class MonitoringWorkbookColumn(
    val label: String,
    val format: MonitoringWorkbookFormat = MonitoringWorkbookFormat.TEXT,
    val width: Int = 28,
)
data class MonitoringWorkbookSheet(
    val name: String,
    val columns: List<MonitoringWorkbookColumn>,
    val rows: List<List<Any?>>,
    val heading: List<String> = emptyList(),
)
data class MonitoringWorkbook(
    val competence: YearMonth,
    val generatedAt: LocalDateTime,
    val generatedBy: String,
    val unitCount: Int,
    val patientCount: Int,
    val hygieneCount: Int,
    val sheets: List<MonitoringWorkbookSheet>,
)
