package com.nsp.dashboard.monitoring.usecase.query

import com.nsp.dashboard.monitoring.domain.MonitoringColumnAlias
import com.nsp.dashboard.monitoring.domain.MonitoringColumnTargets
import com.nsp.dashboard.monitoring.usecase.port.MonitoringRepositoryPort
import com.nsp.dashboard.shared.spreadsheet.IGNORE_COLUMN
import com.nsp.dashboard.monitoring.domain.MonitoringImportBatch
import com.nsp.dashboard.monitoring.usecase.authorization.MonitoringAccessPolicy
import com.nsp.dashboard.monitoring.usecase.port.MonitoringColumnAliasPort
import com.nsp.dashboard.monitoring.usecase.port.MonitoringImportBatchPort
import org.springframework.stereotype.Component

/** Cargas gravadas da planilha do tablet, da mais recente para a mais antiga (até 200). Permissão = a de carregar. */
@Component
class ListMonitoringImportBatchesQuery(private val batches: MonitoringImportBatchPort, private val access: MonitoringAccessPolicy) {
    fun execute(): List<MonitoringImportBatch> { access.require("DISTRIBUTION_MANAGE"); return batches.list(200) }
}

/** `label` = texto da pergunta que a coluna recebe (nulo = "ignorar"). */
data class MonitoringColumnAliasView(val alias: MonitoringColumnAlias, val label: String?)

@Component
class ListMonitoringColumnAliasesQuery(private val aliases: MonitoringColumnAliasPort, private val repository: MonitoringRepositoryPort, private val access: MonitoringAccessPolicy) {
    fun execute(): List<MonitoringColumnAliasView> {
        access.require("DISTRIBUTION_MANAGE")
        val fields = repository.fields()
        return aliases.list().sortedBy { it.key }.map { MonitoringColumnAliasView(it, if (it.target == IGNORE_COLUMN) null else MonitoringColumnTargets.label(fields, it.target)) }
    }
}
