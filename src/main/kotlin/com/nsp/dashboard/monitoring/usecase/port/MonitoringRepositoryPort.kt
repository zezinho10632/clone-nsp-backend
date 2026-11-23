package com.nsp.dashboard.monitoring.usecase.port

import com.nsp.dashboard.monitoring.domain.*
import java.util.UUID

interface MonitoringRepositoryPort {
    fun distribution(periodId: UUID): MonitoringDistribution?
    fun distributions(competence: String): List<MonitoringDistribution>
    fun saveDistribution(distribution: MonitoringDistribution)
    fun deleteDistribution(periodId: UUID)
    fun choices(periodIds: List<UUID>): Map<UUID, Map<String, MonitoringIndicatorChoice>>
    fun saveChoice(choice: MonitoringIndicatorChoice)
    fun deleteChoice(periodId: UUID, meta: String)
    /** Trava global do id do aparelho, inclusive antes do primeiro INSERT. */
    fun lockEntry(id: UUID)
    fun entry(id: UUID): MonitoringEntry?
    fun entries(periodIds: List<UUID>): List<MonitoringEntry>
    fun saveEntry(entry: MonitoringEntry)
    fun offlineUsage(competence: String): List<MonitoringOfflineUsageRow>
    fun fixes(periodIds: List<UUID>): List<MonitoringFix>
    fun appendFix(fix: MonitoringFix, periodId: UUID)
    fun fields(lock: Boolean = false): MonitoringFields
    fun fieldVersions(versions: Set<Long>): Map<Long, MonitoringFields>
    fun saveFields(fields: MonitoringFields)
    /** Todas as regras por unidade (tabela pequena: poucas linhas por unidade). */
    fun sectorRules(): MonitoringSectorRules
    /** Grava o valor para aquele início; o mesmo início na mesma regra é substituído. */
    fun saveSectorRule(rule: MonitoringSectorRule)
}
