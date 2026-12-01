package com.nsp.dashboard.notifications.usecase.query

import com.nsp.dashboard.notifications.domain.*
import com.nsp.dashboard.notifications.usecase.port.NotificationRepositoryPort
import com.nsp.dashboard.notifications.usecase.command.NotificationInput
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import com.nsp.dashboard.shared.domain.NotFoundException
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Component
@Transactional(readOnly = true)
class GetNotificationQuery(private val records: NotificationRepositoryPort, private val organization: OrganizationLookupPort) {
    fun execute(kind: NotificationKind, id: UUID) = records.findById(kind, id) ?: throw NotFoundException(kind.resource, id)
    /** Setor sem taxa no ano não é erro: devolve null (a tela consulta antes de lançar). Setor inexistente segue 404. */
    fun growthRate(sectorId: UUID, year: Int): NotificationRecord? {
        organization.resolveGrowthSector(sectorId)
        return records.findByKey(NotificationKind.GROWTH, NotificationInput(sectorId, year = year, values = emptyMap()))
    }
}
