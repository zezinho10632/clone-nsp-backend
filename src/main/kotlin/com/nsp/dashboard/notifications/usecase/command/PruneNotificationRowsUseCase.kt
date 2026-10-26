package com.nsp.dashboard.notifications.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.*
import com.nsp.dashboard.notifications.domain.NotificationKind
import com.nsp.dashboard.notifications.usecase.port.NotificationRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/**
 * Carga que substitui meses inteiros (lista de notificações): apaga as linhas de classificação, categoria ou descrição
 * desses meses que não vieram na lista, para a soma voltar a bater com o total. Quem chama já travou os períodos.
 */
@Component
class PruneNotificationRowsUseCase(private val records: NotificationRepositoryPort, private val audit: RegisterAuditEntryUseCase) {
    @Transactional
    fun execute(kind: NotificationKind, periodIds: Collection<UUID>, keep: Set<UUID>, reason: String): Int {
        require(kind in setOf(NotificationKind.CLASSIFICATION, NotificationKind.PROFESSIONAL_CATEGORY, NotificationKind.DESCRIPTION, NotificationKind.SELF))
        val stale = records.findByPeriods(kind, periodIds.distinct()).filter { it.id !in keep }
        stale.forEach { records.delete(kind, it.id) }
        if (stale.isNotEmpty()) audit.execute(RegisterAuditEntryInput(AuditAction.DELETE, kind.resource,
            "Removeu ${stale.size} ${if (stale.size == 1) "linha" else "linhas"} de ${kind.auditLabel} que não estão na $reason"))
        return stale.size
    }
}
