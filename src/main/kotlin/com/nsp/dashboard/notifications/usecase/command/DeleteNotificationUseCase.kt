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
class DeleteNotificationUseCase(private val records: NotificationRepositoryPort, private val validate: ValidateNotificationLaunch,
    private val audit: RegisterAuditEntryUseCase, private val text: NotificationAuditText) {
    @Transactional
    fun execute(kind: NotificationKind, id: UUID) {
        val found = records.findById(kind, id) ?: throw NotFoundException(kind.resource, id)
        val period = validate.execute(kind, NotificationInput(found.sectorId, found.periodId, found.year, found.values()))!!
        val r = records.findById(kind, id) ?: throw NotFoundException(kind.resource, id)
        records.delete(kind, id)
        audit.execute(RegisterAuditEntryInput(AuditAction.DELETE, kind.resource, text.delete(kind, r), period.month, period.year, period.sector.name))
    }
}
