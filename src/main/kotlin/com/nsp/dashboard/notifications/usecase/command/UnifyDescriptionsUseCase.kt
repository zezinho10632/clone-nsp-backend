package com.nsp.dashboard.notifications.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.*
import com.nsp.dashboard.notifications.domain.*
import com.nsp.dashboard.notifications.usecase.port.NotificationRepositoryPort
import com.nsp.dashboard.shared.domain.SameName
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.temporal.ChronoUnit

data class UnifyDescriptionsResult(val name: String, val renamed: Int, val merged: Int)

/**
 * Pedido do cliente (24/10): unificar de uma vez as grafias da mesma descrição (acento, maiúscula, plural)
 * em todos os meses e unidades. No mesmo mês, as linhas viram uma só com a soma das quantidades.
 */
@Component
class UnifyDescriptionsUseCase(private val records: NotificationRepositoryPort, private val clock: Clock, private val audit: RegisterAuditEntryUseCase) {
    @Transactional
    fun execute(name: String): UnifyDescriptionsResult {
        val target = name.trim()
        if (target.isEmpty()) throw NotificationValidationException("name", "não deve estar em branco")
        val kind = NotificationKind.DESCRIPTION; val key = SameName.key(target); val now = clock.instant().truncatedTo(ChronoUnit.MICROS)
        val rows = records.findAll(kind).map { it as NotificationByDescription }.filter { SameName.key(it.description) == key }
        var renamed = 0; var merged = 0
        for (group in rows.groupBy { it.periodId }.values) {
            val keep = group.firstOrNull { it.description == target } ?: group.first()
            // Apaga antes de renomear: o índice único do mês compara a descrição sem espaços nas pontas e em minúsculas.
            group.filter { it.id != keep.id }.forEach { records.delete(kind, it.id); merged++ }
            val total = group.sumOf { it.descriptionQuantity }
            if (keep.description != target || total != keep.descriptionQuantity) {
                if (keep.description != target) renamed++
                records.update(kind, keep.copy(description = target, descriptionQuantity = total, updatedAt = now))
            }
        }
        audit.execute(RegisterAuditEntryInput(AuditAction.UPDATE, kind.resource,
            "Unificou as grafias da descrição \"$target\": $renamed ${if (renamed == 1) "linha renomeada" else "linhas renomeadas"} e $merged ${if (merged == 1) "linha somada" else "linhas somadas"} a outra do mesmo mês"))
        return UnifyDescriptionsResult(target, renamed, merged)
    }
}
