package com.nsp.dashboard.files.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.*
import com.nsp.dashboard.files.domain.DataImportKind
import com.nsp.dashboard.files.usecase.query.NotificationListInput
import com.nsp.dashboard.files.usecase.query.NotificationListPreview
import com.nsp.dashboard.files.usecase.query.PreviewNotificationListQuery
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.notifications.domain.NotificationKind
import com.nsp.dashboard.notifications.usecase.command.PruneNotificationRowsUseCase
import com.nsp.dashboard.notifications.usecase.command.UpsertNotificationBatchUseCase
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import com.nsp.dashboard.shared.domain.AccessDeniedException
import com.nsp.dashboard.shared.domain.ValidationException
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

data class NotificationListKindResult(val kind: NotificationKind, val created: Int, val updated: Int, val removed: Int)
data class NotificationListImportResult(val year: Int, val months: List<Int>, val units: Int, val notifications: Int, val kinds: List<NotificationListKindResult>, val batchId: java.util.UUID? = null)

/**
 * Grava a lista de notificações depois que a pessoa conferiu a ficha. Cada mês carregado é substituído: as linhas de
 * classificação, categoria (e descrição, se entram) que não vieram na lista saem, para a soma bater com o total.
 * Tudo numa transação: qualquer falha desfaz a carga inteira.
 */
@Component
class ImportNotificationListUseCase(private val preview: PreviewNotificationListQuery, private val user: CurrentUserProvider,
    private val notifications: UpsertNotificationBatchUseCase, private val prune: PruneNotificationRowsUseCase,
    private val organization: OrganizationLookupPort, private val audit: RegisterAuditEntryUseCase, private val recorder: RecordDataImportBatchUseCase) {
    @Transactional
    fun execute(input: NotificationListInput): NotificationListImportResult {
        val author = user.require()
        val descriptions = input.choices.descriptions == true && input.list.hasDescription
        val permissions = listOfNotNull("NOTIFICATION_TOTAL_CREATE", "SELF_NOTIFICATION_CREATE".takeIf { input.list.hasNotifier },
            "NOTIFICATION_BY_CLASSIFICATION_CREATE", "NOTIFICATION_BY_CLASSIFICATION_DELETE",
            "NOTIFICATION_BY_PROFESSIONAL_CATEGORY_CREATE", "NOTIFICATION_BY_PROFESSIONAL_CATEGORY_DELETE",
            "NOTIFICATION_BY_DESCRIPTION_CREATE".takeIf { descriptions }, "NOTIFICATION_BY_DESCRIPTION_DELETE".takeIf { descriptions })
        permissions.forEach { if (!author.has(it)) throw AccessDeniedException(it) }
        val plan = preview.execute(input)
        plan.problems.firstOrNull()?.let { throw ValidationException("choices", it) }
        val year = plan.year!!
        organization.lockForLaunch(plan.periodIds)
        val reason = "lista de notificações \"${input.fileName}\""
        // Foto antes e depois: o que a lista criou, trocou e apagou (inclusive classificação lançada à mão) fica num lote para poder desfazer (V40).
        val recorded = recorder.around(DataImportKind.NOTIFICATION_LIST, input.fileName, year, plan.periodIds) { write(plan, descriptions, reason) }
        val kinds = recorded.result
        val units = plan.units.filter { it.sector != null && !it.skip }.mapNotNull { it.sector?.id }.distinct().size
        val removed = kinds.sumOf { it.removed }
        audit.execute(RegisterAuditEntryInput(AuditAction.UPSERT_BATCH, "NotificationListImport",
            "Carregou a $reason: ${plan.toLoad} notificações de $units ${if (units == 1) "unidade" else "unidades"} em " +
                "${plan.months.size} ${if (plan.months.size == 1) "mês" else "meses"} de $year; ${kinds.sumOf { it.created }} criações, " +
                "${kinds.sumOf { it.updated }} sobrescritas e $removed ${if (removed == 1) "linha removida" else "linhas removidas"}" +
                (recorded.batchId?.let { " (carga $it)" } ?: ""), null, year))
        return NotificationListImportResult(year, plan.months, units, plan.toLoad, kinds, recorded.batchId)
    }

    private fun write(plan: NotificationListPreview, descriptions: Boolean, reason: String): List<NotificationListKindResult> {
        return listOf(NotificationKind.TOTAL, NotificationKind.SELF, NotificationKind.CLASSIFICATION, NotificationKind.PROFESSIONAL_CATEGORY, NotificationKind.DESCRIPTION).mapNotNull { kind ->
            val items = plan.inputs[kind].orEmpty()
            val replaces = kind in setOf(NotificationKind.CLASSIFICATION, NotificationKind.PROFESSIONAL_CATEGORY) || (kind == NotificationKind.DESCRIPTION && descriptions)
            if (items.isEmpty() && !replaces) return@mapNotNull null
            val result = if (items.isEmpty()) null else notifications.execute(kind, items)
            val removed = if (replaces) prune.execute(kind, plan.periodIds, result?.items.orEmpty().map { it.data.id }.toSet(), reason) else 0
            NotificationListKindResult(kind, result?.created ?: 0, result?.updated ?: 0, removed)
        }
    }
}
