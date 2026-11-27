package com.nsp.dashboard.monitoring.usecase.query

import com.nsp.dashboard.monitoring.domain.*
import com.nsp.dashboard.organization.usecase.port.SectorReference
import java.util.UUID

data class MonitoringUnitView(val distribution: MonitoringDistribution, val sector: SectorReference, val closed: Boolean, val progress: MonitoringProgress, val changes: Int, val calculation: MonitoringCalculation, val choices: Map<String, MonitoringIndicatorChoice> = emptyMap(),
    /** Regras da unidade na competência (perfil de perguntas e tipo), já resolvidas. */
    val rules: MonitoringUnitRules = MonitoringUnitRules.standard, val hygieneOnly: Boolean = false)
data class MonitoringSnapshot(val units: List<MonitoringUnitView>, val entries: List<MonitoringEntry>, val fixes: List<MonitoringFix>, val fields: MonitoringFields)
data class MonitoringUnitEntries(val unit: MonitoringUnitView, val users: Map<UUID, String>, val entries: List<MonitoringEntry>, val fixes: List<MonitoringFix>)
data class MonitoringPanel(val snapshot: MonitoringSnapshot, val calculation: MonitoringCalculation, val records: List<MonitoringRecordView>)

data class MonitoringRecordView(val entry: MonitoringEntry, val unit: MonitoringUnitView, val metas: Map<String, String>, val done: Boolean?, val fixes: Int)
