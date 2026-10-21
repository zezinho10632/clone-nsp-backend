package com.nsp.dashboard.xray.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.*
import com.nsp.dashboard.xray.domain.*
import com.nsp.dashboard.xray.usecase.authorization.XrayAccessPolicy
import com.nsp.dashboard.xray.usecase.port.XrayRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.util.UUID

data class RegisterXrayReportInput(val filename: String?, val pages: Int?)
@Component
class RegisterXrayReportUseCase(private val repository: XrayRepositoryPort, private val access: XrayAccessPolicy,
    private val audit: RegisterAuditEntryUseCase, private val clock: Clock) {
    @Transactional
    fun execute(id: UUID, input: RegisterXrayReportInput) {
        val user = access.requireAccess(); repository.lockWrites()
        val run = repository.run(id) ?: throw XrayMissing("Execução não encontrada")
        val filename = input.filename.orEmpty().take(160)
        if (filename.isEmpty()) throw XrayBadRequest("Nome do arquivo é obrigatório")
        val pages = input.pages?.takeIf { it != 0 }?.let { " · $it páginas" } ?: ""
        repository.appendEvent(XrayEvent(ts = clock.instant(), kind = "relatorio", runId = id, userEmail = user.email, userName = user.name, detail = filename + pages))
        audit.execute(RegisterAuditEntryInput(AuditAction.XRAY_REPORT, "Raio-X", "Relatório da execução #${run.number}: $filename"))
    }
}
