package com.nsp.dashboard.files.usecase.command

import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import com.nsp.dashboard.shared.domain.ConflictException
import java.util.UUID

private val MONTHS = listOf("janeiro", "fevereiro", "março", "abril", "maio", "junho", "julho", "agosto", "setembro", "outubro", "novembro", "dezembro")

/** Trava os períodos na ordem do id. Período fechado diz de qual unidade e mês é, para a tela poder mandar abrir o período. */
fun OrganizationLookupPort.lockForLaunch(periodIds: Collection<UUID>) {
    periodIds.distinct().sorted().forEach { id ->
        try { resolvePeriodForLaunch(id) }
        catch (ex: ConflictException) {
            if (ex.code != "PERIOD_CLOSED") throw ex
            val period = resolvePeriod(id)
            throw ConflictException("O período de ${period.sector.name} em ${MONTHS[period.month - 1]} de ${period.year} está fechado e não aceita lançamento.", "PERIOD_CLOSED")
        }
    }
}
