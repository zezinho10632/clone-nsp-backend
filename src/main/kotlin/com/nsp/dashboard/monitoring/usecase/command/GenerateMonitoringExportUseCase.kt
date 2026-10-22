package com.nsp.dashboard.monitoring.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.monitoring.usecase.port.MonitoringWorkbookWriterPort
import com.nsp.dashboard.monitoring.usecase.query.ExportMonitoringWorkbookQuery
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import java.time.format.DateTimeFormatter
import java.util.Locale

@Component
class GenerateMonitoringExportUseCase(
    private val query: ExportMonitoringWorkbookQuery,
    private val writer: MonitoringWorkbookWriterPort,
    private val audit: RegisterAuditEntryUseCase,
) {
    @Transactional(isolation = Isolation.REPEATABLE_READ)
    fun execute(competence: String): ByteArray {
        val model = query.execute(competence)
        val bytes = writer.write(model)
        val month = model.competence.format(DateTimeFormatter.ofPattern("MMMM/yyyy", Locale.forLanguageTag("pt-BR")))
        audit.execute(RegisterAuditEntryInput(
            AuditAction.MONITORING_EXPORT, "Monitoramento",
            "Exportou a planilha de $month (${model.unitCount} unidades, ${model.patientCount} pacientes, ${model.hygieneCount} observações)",
            model.competence.monthValue, model.competence.year,
        ))
        return bytes
    }
}
