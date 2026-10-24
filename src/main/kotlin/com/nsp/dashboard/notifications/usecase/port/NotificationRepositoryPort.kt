package com.nsp.dashboard.notifications.usecase.port

import com.nsp.dashboard.notifications.domain.*
import com.nsp.dashboard.notifications.usecase.command.NotificationInput
import java.util.UUID

interface NotificationRepositoryPort {
    fun findById(kind: NotificationKind, id: UUID): NotificationRecord?
    fun findByKey(kind: NotificationKind, input: NotificationInput): NotificationRecord?
    fun findByPeriods(kind: NotificationKind, periodIds: List<UUID>): List<NotificationRecord>
    fun findAll(kind: NotificationKind): List<NotificationRecord>
    fun insert(kind: NotificationKind, record: NotificationRecord): Boolean
    fun update(kind: NotificationKind, record: NotificationRecord): Boolean
    fun delete(kind: NotificationKind, id: UUID)
    fun lockSector(id: UUID)
}
