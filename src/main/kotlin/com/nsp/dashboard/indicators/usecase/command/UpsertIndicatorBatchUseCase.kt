package com.nsp.dashboard.indicators.usecase.command

import com.nsp.dashboard.indicators.domain.*
import com.nsp.dashboard.indicators.usecase.port.IndicatorRepositoryPort
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import com.nsp.dashboard.organization.domain.policy.PeriodLaunchPolicy
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.*
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

/** API pública para a importação: toda a lista e auditoria participam da mesma transação. */
@Component
class UpsertIndicatorBatchUseCase(
    private val records: IndicatorRepositoryPort,
    private val organization: OrganizationLookupPort,
    private val currentUser: CurrentUserProvider,
    private val clock: Clock,
    private val audit: RegisterAuditEntryUseCase,
) {
    @Transactional
    fun execute(kind: IndicatorKind, inputs: List<IndicatorInput>): IndicatorBatchResult {
        require(inputs.isNotEmpty()) { "Lote deve conter itens" }
        inputs.forEach { IndicatorPercentages.validateLaunch(kind, it.values) }
        // Ordem estável de locks evita deadlock entre lotes sobrepostos.
        val periods = inputs.map { it.periodId }.distinct().sorted().associateWith(organization::resolvePeriodForLaunch)
        inputs.forEach { input ->
            val period = periods.getValue(input.periodId)
            if (period.sector.id != input.sectorId) throw IndicatorValidationException("sectorId", "Setor deve ser o setor do período") // não observado
            PeriodLaunchPolicy.requireOpen(period.status)
        }
        val author = currentUser.require().id
        var created = 0
        var updated = 0
        var duplicates = 0
        val seen = mutableSetOf<java.util.UUID>()
        val items = inputs.mapIndexed { index, input ->
            // não observado: repetição de período dentro do lote é DUPLICATE; primeira ocorrência vence.
            if (!seen.add(input.periodId)) {
                duplicates++
                IndicatorBatchItem(index, IndicatorItemStatus.DUPLICATE)
            } else if (records.isMonitoringOwned(input.periodId)) {
                // R15: a unidade/competência enviada pertence ao monitoramento, inclusive campos sem dado.
                duplicates++
                IndicatorBatchItem(index, IndicatorItemStatus.MONITORING_PRESERVED)
            } else {
                val old = records.findByPeriod(kind, input.periodId)
                val status = if (old == null) {
                    val record = IndicatorRecords.create(kind, input.periodId, input.sectorId, input.values, author, clock.instant())
                    if (records.insert(kind, record)) { created++; IndicatorItemStatus.CREATED }
                    else {
                        records.update(kind, records.findByPeriod(kind, input.periodId)!!.overwrite(input.values, clock.instant()))
                        updated++; IndicatorItemStatus.UPDATED
                    }
                } else {
                    records.update(kind, old.overwrite(input.values, clock.instant()))
                    updated++; IndicatorItemStatus.UPDATED
                }
                IndicatorBatchItem(index, status)
            }
        }
        // não observado: metadados heterogêneos ficam nulos, sem escolher uma competência arbitrária.
        val month = periods.values.map { it.month }.distinct().singleOrNull()
        val year = periods.values.map { it.year }.distinct().singleOrNull()
        val sector = periods.values.map { it.sector.name }.distinct().singleOrNull()
        audit.execute(RegisterAuditEntryInput(AuditAction.UPSERT_BATCH, kind.resource,
            "Processou $created criações e $updated sobrescritas de ${kind.auditLabel} em lote", month, year, sector))
        return IndicatorBatchResult(inputs.size, created, updated, duplicates, items)
    }
}
