package com.nsp.dashboard.surgery.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.shared.domain.ValidationException
import com.nsp.dashboard.shared.spreadsheet.*
import com.nsp.dashboard.surgery.domain.*
import com.nsp.dashboard.surgery.usecase.authorization.SurgeryAccessPolicy
import com.nsp.dashboard.surgery.usecase.port.SurgeryRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Pedido do cliente (24/10): baixar todos os checklists de cirurgia do mês numa planilha, como no Monitoramento. */
@Component
class ExportSurgeryMonthUseCase(private val repository: SurgeryRepositoryPort, private val access: SurgeryAccessPolicy,
    private val writer: MonthWorkbookWriter, private val audit: RegisterAuditEntryUseCase) {
    @Transactional
    fun execute(competence: String): ByteArray {
        val user = access.requireCentral()
        val month = MonthNames.parse(competence) ?: throw ValidationException("competence", "Informe o mês no formato AAAA-MM")
        val rows = repository.list().filter { access.visible(user, it.userId) && it.competence == competence }
            .sortedWith(compareBy<SurgeryChecklist> { it.procedureDate.orEmpty() }.thenBy { it.id })
        val questions = SurgeryCatalog.questions
        val columns = listOf(SheetColumn("Setor", width = 20), SheetColumn("Unidade de origem", width = 20),
            SheetColumn("Data do procedimento", CellFormat.DATE, 14), SheetColumn("Data de admissão", CellFormat.DATE, 14), SheetColumn("Data da coleta", CellFormat.DATE, 14),
            SheetColumn("Iniciais", width = 10), SheetColumn("Registro", width = 14)) +
            questions.map { SheetColumn(it.label, width = 30) } +
            listOf(SheetColumn("Conformidade", CellFormat.PERCENT, 14), SheetColumn("Completo", width = 10), SheetColumn("Origem", width = 12),
                SheetColumn("Lançado por", width = 24), SheetColumn("Lançado em", CellFormat.DATE_TIME, 18),
                SheetColumn("Alterado por", width = 24), SheetColumn("Alterado em", CellFormat.DATE_TIME, 18))
        val data = rows.map { r ->
            listOf(r.sector?.let { SurgeryCatalog.sectors[it] ?: it }, r.unit, day(r.procedureDate), day(r.admissionDate), day(r.collectionDate), r.initials, r.record) +
                questions.map { q -> r.answers[q.key]?.ifEmpty { null } ?: if (!q.applies(r.answers)) "não se aplica (condicional)" else if (q.kind == "conf" && SurgeryRules.unfilledRule(r.competence)) SurgeryRules.UNFILLED else null } +
                listOf(r.score.pct?.div(100), if (r.complete) "SIM" else "NÃO", r.origin, r.displayUserName, local(r.createdAt), r.updatedBy, local(r.updatedAt))
        }
        val title = MonthNames.title(month)
        val bytes = writer.write(listOf(SheetModel("Cirurgia Segura · ${month.monthValue.toString().padStart(2, '0')}-${month.year}", columns, data,
            listOf("Cirurgia Segura · checklists de $title", "${rows.size} ${if (rows.size == 1) "checklist" else "checklists"}"))))
        audit.execute(RegisterAuditEntryInput(AuditAction.SURGERY_EXPORT, "Cirurgia Segura", "Exportou a planilha de $title (${rows.size} checklists)", month.monthValue, month.year))
        return bytes
    }
    private fun day(value: String?) = value?.takeIf { it.length == 10 }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    private fun local(at: Instant?) = at?.atZone(ZoneId.of("America/Sao_Paulo"))?.toLocalDateTime()
}
