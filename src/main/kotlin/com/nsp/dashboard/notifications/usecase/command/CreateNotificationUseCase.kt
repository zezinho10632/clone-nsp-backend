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
import java.time.Clock
import java.util.UUID

@Component
class CreateNotificationUseCase(private val records: NotificationRepositoryPort, private val validate: ValidateNotificationLaunch,
    private val currentUser: CurrentUserProvider, private val clock: Clock, private val audit: RegisterAuditEntryUseCase, private val text: NotificationAuditText,
    private val organization: OrganizationLookupPort) {
    @Transactional
    fun execute(kind: NotificationKind, input: NotificationInput): NotificationRecord {
        val period = validate.execute(kind, input)
        if (kind == NotificationKind.GROWTH) records.lockSector(input.sectorId)
        records.findByKey(kind, input)?.let { throw DuplicateNotificationException(it) }
        val r = NotificationRecords.create(kind, input.periodId, input.sectorId, input.year, input.values, currentUser.require().id, clock.instant())
        if (!records.insert(kind, r)) throw DuplicateNotificationException(records.findByKey(kind, input)!!)
        audit.execute(RegisterAuditEntryInput(AuditAction.INSERT, kind.resource, text.create(kind, r), period?.month, period?.year ?: input.year, period?.sector?.name ?: organization.resolveSector(input.sectorId).name))
        return r
    }
}
