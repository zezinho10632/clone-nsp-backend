package com.nsp.dashboard.monitoring.usecase.command

import com.nsp.dashboard.monitoring.domain.*
import com.nsp.dashboard.monitoring.usecase.authorization.MonitoringAccessPolicy
import com.nsp.dashboard.monitoring.usecase.port.MonitoringRepositoryPort
import com.nsp.dashboard.identity.usecase.query.GetUserReferenceQuery
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.organization.usecase.command.CreatePeriodsUseCase
import com.nsp.dashboard.organization.usecase.command.CreatePeriodsInput
import com.nsp.dashboard.shared.domain.*
import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.*
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

data class SaveMonitoringDistributionInput(val competence: String, val sectorId: UUID, val collaboratorId: UUID, val quotas: Map<String, Int>, val extra: Set<UUID>, val replaceExisting: Boolean = false, val hygieneResponsible: UUID? = null)
@Component
class SaveMonitoringDistributionUseCase(
    private val repository: MonitoringRepositoryPort, private val access: MonitoringAccessPolicy, private val users: GetUserReferenceQuery,
    private val periods: CreatePeriodsUseCase, private val audit: RegisterAuditEntryUseCase,
) {
    @Transactional
    fun execute(input: SaveMonitoringDistributionInput): MonitoringDistribution {
        access.require("DISTRIBUTION_MANAGE")
        val month = MonitoringCompetence.parse(input.competence)
        val user = users.execute(input.collaboratorId)
        if (user.role != Role.COLLABORATOR || !user.active) throw ValidationException("collaboratorId", "Selecione um colaborador de monitoramento ativo")
        input.extra.forEach { if (!users.execute(it).active) throw ValidationException("extra", "Acesso extra exige usuário ativo") }
        val hygieneUser = input.hygieneResponsible?.let { id ->
            val selected = users.execute(id)
            if (selected.role != Role.COLLABORATOR || !selected.active) throw ValidationException("hygieneResponsible", "Selecione um colaborador de monitoramento ativo")
            MonitoringUser(selected.id, selected.name, selected.email)
        }
        // Distribuir também prepara o Period da unidade se ele ainda não existir.
        periods.execute(CreatePeriodsInput(listOf(month.year), listOf(input.sectorId), month.monthValue, month.monthValue))
        val period = access.period(input.competence, input.sectorId, lock = true)
        val old = repository.distribution(period.id)
        if (old != null && old.responsible.id != user.id && !input.replaceExisting) throw ConflictException("Unidade já está com outro colaborador neste mês (cada unidade tem um só colaborador por mês)")
        val distribution = MonitoringDistribution(period.id, input.competence, input.sectorId, MonitoringUser(user.id, user.name, user.email), input.quotas, input.extra, old?.sent, old?.approved, hygieneUser)
        distribution.validate()
        repository.saveDistribution(distribution)
        audit.execute(RegisterAuditEntryInput(AuditAction.UPDATE, "MonitoringDistribution", "Distribuiu unidade ao colaborador ${user.id}; quantidades ${input.quotas}; acessos extras ${input.extra}; responsável Meta 05 ${input.hygieneResponsible}", month.monthValue, month.year, period.sector.name))
        return distribution
    }
}
