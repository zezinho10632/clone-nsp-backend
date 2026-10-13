package com.nsp.dashboard.notifications.usecase.command

import com.nsp.dashboard.notifications.domain.*
import com.nsp.dashboard.notifications.usecase.query.resolveGrowthSector
import com.nsp.dashboard.organization.usecase.port.*
import com.nsp.dashboard.organization.domain.policy.PeriodLaunchPolicy
import org.springframework.stereotype.Component
import java.util.UUID

/** Política de lançamento compartilhada apenas pelos comandos deste contexto. */
@Component
class ValidateNotificationLaunch(private val organization: OrganizationLookupPort) {
    fun values(kind: NotificationKind, input: NotificationInput) {
        NotificationValues.validateLaunch(kind, input.values)
        if (kind == NotificationKind.GROWTH) NotificationValues.validateYear(requireNotNull(input.year))
    }
    fun execute(kind: NotificationKind, input: NotificationInput): PeriodReference? {
        values(kind, input)
        val period = if (kind == NotificationKind.GROWTH) { organization.resolveGrowthSector(input.sectorId); null }
        else organization.resolvePeriodForLaunch(requireNotNull(input.periodId)).also {
            if (it.sector.id != input.sectorId) throw NotificationValidationException("sectorId", "Setor deve ser o setor do período") // não observado
            PeriodLaunchPolicy.requireOpen(it.status)
        }
        input.values["classificationId"]?.let { organization.resolveClassification(it as UUID) }
        input.values["professionalCategoryId"]?.let { organization.resolveProfessionalCategory(it as UUID) }
        return period
    }
}
