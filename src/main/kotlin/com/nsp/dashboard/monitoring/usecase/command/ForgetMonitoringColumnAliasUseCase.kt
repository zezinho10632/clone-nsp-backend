package com.nsp.dashboard.monitoring.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.monitoring.usecase.authorization.MonitoringAccessPolicy
import com.nsp.dashboard.monitoring.usecase.port.MonitoringColumnAliasPort
import com.nsp.dashboard.monitoring.usecase.port.MonitoringRepositoryPort
import com.nsp.dashboard.monitoring.domain.MonitoringColumnTargets
import com.nsp.dashboard.shared.domain.NotFoundException
import com.nsp.dashboard.shared.spreadsheet.IGNORE_COLUMN
import com.nsp.dashboard.shared.spreadsheet.ImportColumnKey
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

/** Esquece uma coluna ensinada: nas próximas cargas ela volta a ser lida pelo reconhecimento de sempre. */
@Component
class ForgetMonitoringColumnAliasUseCase(private val aliases: MonitoringColumnAliasPort, private val repository: MonitoringRepositoryPort,
    private val access: MonitoringAccessPolicy, private val audit: RegisterAuditEntryUseCase) {
    @Transactional
    fun execute(key: String) {
        access.require("DISTRIBUTION_MANAGE")
        val normalized = ImportColumnKey.of(key)
        val alias = aliases.list().firstOrNull { it.key == normalized } ?: throw NotFoundException("MonitoringColumnAlias", key, message = "Coluna ensinada não encontrada")
        aliases.delete(alias.key)
        val target = if (alias.target == IGNORE_COLUMN) "ignorar" else MonitoringColumnTargets.label(repository.fields(), alias.target)
        audit.execute(RegisterAuditEntryInput(AuditAction.DELETE, "MonitoringEntry", "Esqueceu a coluna ensinada \"${alias.title}\" → $target"))
    }
}
