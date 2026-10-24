package com.nsp.dashboard.birth.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.birth.domain.*
import com.nsp.dashboard.birth.usecase.authorization.BirthAccessPolicy
import com.nsp.dashboard.birth.usecase.port.BirthRepositoryPort
import com.nsp.dashboard.shared.domain.ValidationException
import com.nsp.dashboard.shared.spreadsheet.*
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Pedido do cliente (24/10): baixar todos os checklists de parto do mês numa planilha, como no Monitoramento. */
@Component
class ExportBirthMonthUseCase(private val repository: BirthRepositoryPort, private val access: BirthAccessPolicy,
    private val writer: MonthWorkbookWriter, private val audit: RegisterAuditEntryUseCase) {
    @Transactional
    fun execute(competence: String): ByteArray {
        val user = access.requireCentral()
        val month = MonthNames.parse(competence) ?: throw ValidationException("competence", "Informe o mês no formato AAAA-MM")
        val rows = repository.list().filter { access.visible(user, it.userId) && it.competence == competence }
            .sortedWith(compareBy<BirthChecklist> { it.birthDate.orEmpty() }.thenBy { it.id })
        val questions = BirthCatalog.questions
        val columns = listOf(SheetColumn("Data do parto", CellFormat.DATE, 14), SheetColumn("Data da coleta", CellFormat.DATE, 14),
            SheetColumn("Iniciais", width = 10), SheetColumn("Registro", width = 14), SheetColumn("Responsável", width = 28)) +
            questions.flatMap { q -> listOf(SheetColumn(q.label, width = 30)) + listOfNotNull(q.detailLabel?.let { SheetColumn("${q.label} · $it", width = 24) }) } +
            listOf(SheetColumn("Perda sanguínea (mL)", CellFormat.DECIMAL, 14), SheetColumn("Perda sanguínea · IC", CellFormat.DECIMAL, 14),
                SheetColumn("Preenchimento", CellFormat.PERCENT, 14), SheetColumn("Conformidade", CellFormat.PERCENT, 14), SheetColumn("Origem", width = 12),
                SheetColumn("Lançado por", width = 24), SheetColumn("Lançado em", CellFormat.DATE_TIME, 18),
                SheetColumn("Alterado por", width = 24), SheetColumn("Alterado em", CellFormat.DATE_TIME, 18))
        val data = rows.map { r ->
            listOf(day(r.birthDate), day(r.collectionDate), r.initials, r.record, r.displayResponsible) +
                questions.flatMap { q ->
                    listOf(if (q.type == "multi") r.multi[q.key]?.joinToString(", ") else r.answers[q.key]) +
                        (if (q.detailLabel != null) listOf(r.details[q.key]) else emptyList())
                } +
                listOf(r.bloodLossMl, r.bloodLossIc, BirthRules.fillScore(r).pct?.div(100), BirthRules.confScore(r).pct?.div(100), r.origin,
                    r.userName, local(r.createdAt), r.updatedBy, local(r.updatedAt))
        }
        val title = MonthNames.title(month)
        val bytes = writer.write(listOf(SheetModel("Parto Seguro · ${month.monthValue.toString().padStart(2, '0')}-${month.year}", columns, data,
            listOf("Parto Seguro · checklists de $title", "${rows.size} ${if (rows.size == 1) "checklist" else "checklists"}"))))
        audit.execute(RegisterAuditEntryInput(AuditAction.BIRTH_EXPORT, "Parto Seguro", "Exportou a planilha de $title (${rows.size} checklists)", month.monthValue, month.year))
        return bytes
    }
    private fun day(value: String?) = value?.takeIf { it.length == 10 }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    private fun local(at: Instant?) = at?.atZone(ZoneId.of("America/Sao_Paulo"))?.toLocalDateTime()
}
