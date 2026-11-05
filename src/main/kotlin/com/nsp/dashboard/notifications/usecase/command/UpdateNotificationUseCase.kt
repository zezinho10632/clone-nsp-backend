package com.nsp.dashboard.notifications.usecase.command

import com.nsp.dashboard.notifications.domain.*
import com.nsp.dashboard.notifications.usecase.port.NotificationRepositoryPort
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.*
import com.nsp.dashboard.shared.domain.NotFoundException
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import com.nsp.dashboard.shared.domain.RecordVersion
import java.time.Clock
import java.time.Instant
import java.util.UUID

@Component
class UpdateNotificationUseCase(private val records: NotificationRepositoryPort, private val validate: ValidateNotificationLaunch,
    private val organization: OrganizationLookupPort, private val clock: Clock, private val audit: RegisterAuditEntryUseCase, private val text: NotificationAuditText) {
    @Transactional
    fun execute(kind: NotificationKind, id: UUID, values: Map<String, Any>, baseUpdatedAt: Instant? = null): NotificationRecord {
        NotificationValues.validate(values)
        val found = records.findById(kind, id) ?: throw NotFoundException(kind.resource, id)
        val period = validate.execute(kind, NotificationInput(found.sectorId, found.periodId, found.year, found.values() + values))
        if (kind == NotificationKind.GROWTH) records.lockSector(found.sectorId)
        val old = records.findById(kind, id) ?: throw NotFoundException(kind.resource, id)
        old.updatedAt?.let { RecordVersion.requireBase(baseUpdatedAt, it) }
        val r = NotificationRecords.overwrite(kind, old, values, clock.instant())
        val input = NotificationInput(r.sectorId, r.periodId, r.year, r.values())
        records.findByKey(kind, input)?.takeIf { it.id != id }?.let { throw DuplicateNotificationException(it) }
        if (!records.update(kind, r)) throw NotFoundException(kind.resource, id)
        audit.execute(RegisterAuditEntryInput(AuditAction.UPDATE, kind.resource, text.update(kind, old, r), period?.month, period?.year ?: r.year, period?.sector?.name ?: organization.resolveSector(r.sectorId).name))
        return r
    }
}
