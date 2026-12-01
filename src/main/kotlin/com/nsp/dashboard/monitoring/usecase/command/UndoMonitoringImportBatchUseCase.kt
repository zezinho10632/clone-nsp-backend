package com.nsp.dashboard.monitoring.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.monitoring.domain.*
import com.nsp.dashboard.monitoring.usecase.authorization.MonitoringAccessPolicy
import com.nsp.dashboard.monitoring.usecase.port.MonitoringImportBatchPort
import com.nsp.dashboard.monitoring.usecase.port.MonitoringRepositoryPort
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import com.nsp.dashboard.shared.domain.ConflictException
import com.nsp.dashboard.shared.domain.NotFoundException
import com.nsp.dashboard.shared.spreadsheet.ImportChangeCollector
import com.nsp.dashboard.shared.spreadsheet.ImportChangeField
import com.nsp.dashboard.shared.spreadsheet.ImportChangeText
import com.nsp.dashboard.shared.spreadsheet.ImportChangedChecklist
import com.nsp.dashboard.shared.spreadsheet.ImportChecklistRef
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.temporal.ChronoUnit
import java.util.UUID

/**
 * Desfazer uma carga da planilha do tablet (V39). `dry` = ensaio: só conta. Criados pela carga são apagados; atualizados voltam ao registro
 * anterior guardado; o que mudou depois da carga (corrigido na tela ou por outra carga), o que está em mês fechado e o que está em unidade
 * já aprovada ficam como estão; o que já não existe só é contado. Carga já desfeita → 409. Permissão = a de carregar (DISTRIBUTION_MANAGE).
 */
@Component
class UndoMonitoringImportBatchUseCase(
    private val batches: MonitoringImportBatchPort, private val repository: MonitoringRepositoryPort, private val organization: OrganizationLookupPort,
    private val access: MonitoringAccessPolicy, private val audit: RegisterAuditEntryUseCase, private val clock: Clock,
) {
    private data class Row(val item: MonitoringImportBatchItem, val current: MonitoringEntry?, val outcome: MonitoringUndoOutcome)

    @Transactional
    fun execute(batchId: UUID, dry: Boolean): MonitoringUndoPlan {
        access.require("DISTRIBUTION_MANAGE")
        val user = access.user()
        val batch = batches.get(batchId, lock = !dry) ?: throw NotFoundException("MonitoringImportBatch", batchId, message = "Carga não encontrada")
        if (batch.undone) throw ConflictException("Esta carga já foi desfeita por ${batch.undoneByName} em ${SHOWN.format(batch.undoneAt)}", "IMPORT_ALREADY_UNDONE")
        val fields = repository.fields(); val rules = repository.sectorRules()
        val rows = batches.items(batchId).map { item ->
            if (!dry) repository.lockEntry(item.entryId)
            val current = repository.entry(item.entryId)
            val period = runCatching { access.period(item.competence, item.sectorId) }.getOrNull()
            val closed = period?.status?.name == "CLOSED"
            val approved = period?.let { repository.distribution(it.id)?.approved != null } == true
            Row(item, current, MonitoringUndoPolicy.outcome(item, current, closed, approved))
        }
        // Antes e depois para a tela (calculado antes de mexer em qualquer coisa). Nunca entra na auditoria.
        val sectorNames = rows.map { it.item.sectorId }.distinct().associateWith { runCatching { organization.resolveSector(it).name }.getOrDefault("") }
        fun ref(entry: MonitoringEntry, sectorId: UUID) = ImportChecklistRef(
            (if (entry.data.kind == "patient") entry.data.name else entry.data.professional)?.ifBlank { null },
            (entry.data.monitoringDate)?.toString(), null, sectorNames[sectorId]?.ifBlank { null }, null, null)
        val restoredChanges = ImportChangeCollector<ImportChangedChecklist>()
        val deletedItems = ImportChangeCollector<ImportChecklistRef>()
        rows.forEach { (item, current, outcome) ->
            if (outcome == MonitoringUndoOutcome.DELETE) ref(current!!, item.sectorId).let { r -> deletedItems.add(r) { r } }
            if (outcome == MonitoringUndoOutcome.RESTORE) restoredChanges.add(ref(current!!, item.sectorId)) {
                val before = batches.previous(batchId, item.entryId)
                val view = fields.forProfile(rules.of(item.sectorId, sectorNames[item.sectorId].orEmpty(), item.competence).profile)
                ImportChangedChecklist(ref(current!!, item.sectorId), before?.let { changes(current.data, it.data, view) }.orEmpty())
            }
        }
        val now = clock.instant().truncatedTo(ChronoUnit.MICROS)
        if (!dry) rows.forEach { (item, current, outcome) ->
            when (outcome) {
                MonitoringUndoOutcome.DELETE -> batches.remove(item.entryId)
                MonitoringUndoOutcome.RESTORE -> {
                    val before = batches.previous(batchId, item.entryId)
                    batches.restore(batchId, item.entryId)
                    // O histórico da correção continua: a volta também é uma alteração do lançamento.
                    if (before != null) {
                        val name = sectorNames[item.sectorId].orEmpty()
                        val view = fields.forProfile(rules.of(item.sectorId, name, item.competence).profile)
                        val sent = repository.distribution(current!!.periodId)?.sent != null
                        MonitoringCorrections.diff(current.data, before.data).forEach { change ->
                            repository.appendFix(MonitoringFix(UUID.randomUUID(), item.entryId, item.sectorId, name, item.competence, before.data.label(), change.field,
                                view.questionLabel(change.field), change.before, change.after, "Carga ${batch.fileName} desfeita", sent, user.id, user.name, user.email, now), current.periodId)
                        }
                    }
                }
                else -> {}
            }
        }
        fun count(o: MonitoringUndoOutcome) = rows.count { it.outcome == o }
        val months = rows.groupBy { it.item.competence }.toSortedMap().map { (c, list) ->
            MonitoringUndoMonth(c, list.count { it.outcome == MonitoringUndoOutcome.DELETE }, list.count { it.outcome == MonitoringUndoOutcome.RESTORE },
                list.count { it.outcome in KEPT }, list.count { it.outcome == MonitoringUndoOutcome.GONE })
        }
        val plan = MonitoringUndoPlan(batch, count(MonitoringUndoOutcome.DELETE), count(MonitoringUndoOutcome.RESTORE), count(MonitoringUndoOutcome.KEPT_CHANGED),
            count(MonitoringUndoOutcome.KEPT_CLOSED), count(MonitoringUndoOutcome.KEPT_APPROVED), count(MonitoringUndoOutcome.GONE), months, executed = !dry,
            restoredChanges = restoredChanges.list(), deletedItems = deletedItems.list())
        if (dry) return plan
        batches.markUndone(batchId, user.id, user.name, now)
        // Só contagens, arquivo e id da carga: nada de iniciais, registro ou resposta (LGPD).
        audit.execute(RegisterAuditEntryInput(AuditAction.MONITORING_IMPORT, "MonitoringEntry",
            "Desfez a carga ${batch.id} (${batch.fileName}): ${plan.deleted} apagados, ${plan.restored} voltaram ao que eram, ${plan.kept} ficaram como estavam " +
                "(${plan.keptChangedLater} mudaram depois, ${plan.keptClosedMonth} em mês fechado, ${plan.keptApproved} em unidade aprovada), ${plan.gone} já não existiam"))
        return plan.copy(batch = batch.copy(undoneAt = now, undoneById = user.id, undoneByName = user.name))
    }

    /** O que muda de hoje para o que era antes da carga, em texto legível. Registro só diz que mudou. */
    private fun changes(now: MonitoringEntryData, before: MonitoringEntryData, view: MonitoringFields): List<ImportChangeField> =
        MonitoringCorrections.diff(now, before).map { change ->
            val hidden = change.field == "record"
            ImportChangeField(change.field, null, null, view.questionLabel(change.field), if (hidden) null else readable(change.before), if (hidden) null else readable(change.after), hidden)
        }
    private fun readable(value: String?) = ImportChangeText.answer(value)?.let { ImportChangeText.date(it) ?: it }

    private companion object {
        val KEPT = setOf(MonitoringUndoOutcome.KEPT_CHANGED, MonitoringUndoOutcome.KEPT_CLOSED, MonitoringUndoOutcome.KEPT_APPROVED)
        val SHOWN: java.time.format.DateTimeFormatter = java.time.format.DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm").withZone(java.time.ZoneId.of("America/Sao_Paulo"))
    }
}
