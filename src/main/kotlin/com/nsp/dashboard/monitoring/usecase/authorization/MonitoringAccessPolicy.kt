package com.nsp.dashboard.monitoring.usecase.authorization

import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.monitoring.domain.*
import com.nsp.dashboard.monitoring.usecase.port.MonitoringRepositoryPort
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import com.nsp.dashboard.shared.domain.AccessDeniedException
import com.nsp.dashboard.shared.domain.NotFoundException
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class MonitoringAccessPolicy(
    private val current: CurrentUserProvider,
    private val repository: MonitoringRepositoryPort,
    private val organization: OrganizationLookupPort,
) {
    fun user() = current.require().let { MonitoringUser(it.id, it.name, it.email) }
    fun require(permission: String) {
        val user = current.require()
        if (!user.has("MONITORING_$permission")) throw AccessDeniedException()
    }
    fun requireAny(vararg permissions: String) {
        val user = current.require()
        if (permissions.none { user.has("MONITORING_$it") }) throw AccessDeniedException()
    }
    fun requireRead() {
        if (current.require().permissions.none { it.startsWith("MONITORING_") }) throw AccessDeniedException()
    }
    /** Field configuration is shared; it does not grant access to patient records. */
    fun requireEntryRead() {
        val readable = setOf("MONITORING_ENTRY_CREATE", "MONITORING_ENTRY_UPDATE", "MONITORING_ENTRY_DELETE",
            "MONITORING_SEND", "MONITORING_PANEL_VIEW")
        if (current.require().permissions.none { it in readable }) throw AccessDeniedException()
    }
    fun visible(distribution: MonitoringDistribution): Boolean {
        val user = current.require()
        return user.role != Role.COLLABORATOR || distribution.responsible.id == user.id || user.id in distribution.extra || distribution.hygieneResponsible?.id == user.id
    }
    /** Tela só de leitura do Painel (Assistente): vê todas as unidades no Painel, sem ganhar escopo para lançar, enviar ou aprovar. */
    private fun readsWholePanel() = PANEL_READ_SCREEN in current.require().screens
    fun visibleInPanel(distribution: MonitoringDistribution) = visible(distribution) || readsWholePanel()
    fun panelUnit(competence: String, sectorId: UUID): MonitoringDistribution {
        if (!readsWholePanel()) return unit(competence, sectorId)
        requireRead()
        return repository.distribution(period(competence, sectorId).id) ?: throw NotFoundException("MonitoringDistribution", sectorId)
    }
    fun period(competence: String, sectorId: UUID, lock: Boolean = false): com.nsp.dashboard.organization.usecase.port.PeriodReference {
        val month = MonitoringCompetence.parse(competence)
        val period = organization.listPeriods(sectorId, month.year).find { it.month == month.monthValue } ?: throw NotFoundException("Period", competence)
        return if (lock) organization.resolvePeriodForLaunch(period.id) else period
    }
    fun unit(competence: String, sectorId: UUID, lock: Boolean = false): MonitoringDistribution {
        requireRead()
        // Fora do escopo sempre resulta em 403, inclusive quando a distribuição não existe.
        if (current.require().role == Role.COLLABORATOR && repository.distributions(competence).none { it.sectorId == sectorId && visible(it) }) throw AccessDeniedException()
        val period = period(competence, sectorId, lock)
        val distribution = repository.distribution(period.id) ?: throw NotFoundException("MonitoringDistribution", sectorId)
        if (!visible(distribution)) throw AccessDeniedException()
        if (lock && period.status.name == "CLOSED" && current.require().role != Role.ADMIN) throw MonitoringClosedException()
        return distribution
    }
    /** A atribuição da Meta 05 não libera fichas de pacientes, nem mesmo pelo acesso extra. */
    fun hygieneOnly(unit: MonitoringDistribution) = current.require().let {
        it.role == Role.COLLABORATOR && unit.hygieneResponsible?.id == it.id && unit.responsible.id != it.id
    }
    fun requireKind(unit: MonitoringDistribution, kind: String, creating: Boolean = false) {
        if (kind == "patient" && hygieneOnly(unit)) throw AccessDeniedException()
        if (creating && kind == "hygiene" && current.require().role == Role.COLLABORATOR &&
            unit.hygieneResponsible != null && unit.hygieneResponsible.id != current.require().id) throw AccessDeniedException()
    }
    fun requireUnitSend(unit: MonitoringDistribution) {
        if (hygieneOnly(unit)) throw AccessDeniedException()
    }
    fun requireAuthor(entry: MonitoringEntry) {
        if (current.require().role == Role.COLLABORATOR && entry.createdBy.id != current.require().id) throw AccessDeniedException()
    }

    private companion object { const val PANEL_READ_SCREEN = "monitoramento-painel-leitura" }
}
