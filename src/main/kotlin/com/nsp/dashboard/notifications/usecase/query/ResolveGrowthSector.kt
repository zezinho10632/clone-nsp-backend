package com.nsp.dashboard.notifications.usecase.query

import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import com.nsp.dashboard.organization.usecase.port.SectorReference
import com.nsp.dashboard.shared.domain.NotFoundException
import java.util.UUID

/** Mensagem observada de growth-rates difere da mensagem geral de organization. */
internal fun OrganizationLookupPort.resolveGrowthSector(id: UUID): SectorReference = try {
    resolveSector(id)
} catch (ex: NotFoundException) {
    throw NotFoundException("Sector", id, "NOT_FOUND", "Setor não encontrado com ID: $id")
}
