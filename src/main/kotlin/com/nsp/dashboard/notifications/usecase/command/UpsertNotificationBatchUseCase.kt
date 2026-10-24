package com.nsp.dashboard.notifications.usecase.command

import com.nsp.dashboard.notifications.domain.*
import com.nsp.dashboard.notifications.usecase.port.NotificationRepositoryPort
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.*
import com.nsp.dashboard.shared.domain.NotFoundException
import com.nsp.dashboard.shared.domain.SameName
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.util.UUID

/** API pública para files: lista inteira e auditoria na mesma transação. */
@Component
class UpsertNotificationBatchUseCase(private val records: NotificationRepositoryPort, private val validate: ValidateNotificationLaunch,
    private val organization: OrganizationLookupPort, private val currentUser: CurrentUserProvider, private val clock: Clock, private val audit: RegisterAuditEntryUseCase) {
    @Transactional
    fun execute(kind: NotificationKind, inputs: List<NotificationInput>): NotificationBatchResult {
        if (inputs.isEmpty()) throw NotificationValidationException("items", "não deve estar vazio")
        inputs.forEach { validate.values(kind, it) }
        // Locks na mesma ordem nos lotes e nos comandos individuais.
        val periods = inputs.mapNotNull { it.periodId }.distinct().sorted().associateWith(organization::resolvePeriodForLaunch)
        if (kind == NotificationKind.GROWTH) inputs.map { it.sectorId }.distinct().sorted().forEach(records::lockSector)
        inputs.forEach { validate.execute(kind, it) }
        var created = 0; var updated = 0; var duplicates = 0
        val seen = mutableSetOf<List<Any?>>(); val touched = mutableSetOf<UUID>()
        val items = inputs.mapIndexed { index, input ->
            val key = listOf(input.periodId, input.sectorId, input.year, input.values["classificationId"], input.values["professionalCategoryId"], (input.values["description"] as String?)?.let(NotificationValues::normalize))
            // não observado: repetição de chave no lote é DUPLICATE; primeira ocorrência vence, como indicators.
            if (!seen.add(key)) {
                duplicates++
                NotificationBatchItem(index, NotificationItemStatus.DUPLICATE, records.findByKey(kind, input)!!)
            } else {
                val old = records.findByKey(kind, input) ?: sameDescription(kind, input, touched)
                var r = if (old == null) NotificationRecords.create(kind, input.periodId, input.sectorId, input.year, input.values, currentUser.require().id, clock.instant())
                    else NotificationRecords.overwrite(kind, old, input.values, clock.instant())
                val status = if (old == null && records.insert(kind, r)) { created++; NotificationItemStatus.CREATED }
                    else {
                        if (old == null) r = NotificationRecords.overwrite(kind, records.findByKey(kind, input)!!, input.values, clock.instant())
                        records.update(kind, r); updated++; NotificationItemStatus.UPDATED
                    }
                touched += r.id
                NotificationBatchItem(index, status, r)
            }
        }
        // não observado: metadados heterogêneos ficam nulos; texto UPSERT segue indicators atual.
        val month = periods.values.map { it.month }.distinct().singleOrNull()
        val year = inputs.map { it.year ?: periods[it.periodId]?.year }.distinct().singleOrNull()
        val sector = inputs.map { organization.resolveSector(it.sectorId).name }.distinct().singleOrNull()
        audit.execute(RegisterAuditEntryInput(AuditAction.UPSERT_BATCH, kind.resource, "Processou $created criações e $updated sobrescritas de ${kind.auditLabel} em lote", month, year, sector))
        return NotificationBatchResult(inputs.size, created, updated, duplicates, items)
    }

    /**
     * Descrição já lançada no mês com outra grafia ("ASSISTENCIA" × "ASSISTÊNCIA", "FALHA" × "FALHAS"): a planilha
     * substitui essa linha em vez de criar outra (em 20/10 isso somou 4 notificações a mais no CHD de setembro).
     * Linha já gravada por este lote não entra: duas grafias na mesma planilha continuam linhas separadas.
     */
    private fun sameDescription(kind: NotificationKind, input: NotificationInput, touched: Set<UUID>): NotificationRecord? {
        if (kind != NotificationKind.DESCRIPTION || input.periodId == null) return null
        val key = SameName.key(input.values["description"] as String)
        return records.findByPeriods(kind, listOf(input.periodId)).firstOrNull { it.id !in touched && SameName.key((it as NotificationByDescription).description) == key }
    }
}
