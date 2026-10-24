package com.nsp.dashboard.reporting.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.indicators.domain.IndicatorKind
import com.nsp.dashboard.notifications.domain.NotificationKind
import com.nsp.dashboard.reporting.domain.ReportingBadRequest
import com.nsp.dashboard.reporting.usecase.query.ReadReportingSnapshotQuery
import com.nsp.dashboard.shared.spreadsheet.*
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

/**
 * Pedido do cliente (24/10): baixar numa planilha tudo o que foi lançado no mês, de todas as unidades
 * (notificações e indicadores). São os números guardados no sistema, já somados por unidade: a planilha
 * de origem tem uma linha por notificação, que o sistema não guarda.
 */
@Component
class ExportLaunchMonthUseCase(private val snapshots: ReadReportingSnapshotQuery, private val writer: MonthWorkbookWriter,
    private val audit: RegisterAuditEntryUseCase) {
    @Transactional
    fun execute(competence: String): ByteArray {
        val month = MonthNames.parse(competence)?.takeIf { it.year in 2000..2100 } ?: throw ReportingBadRequest()
        val snapshot = snapshots.execute(listOf(month.year), null)
        val periods = snapshot.periods.filter { it.month == month.monthValue }.sortedBy { it.sector.name }
        fun notif(kind: NotificationKind, periodId: UUID) = snapshot.notifications[kind]?.get(periodId).orEmpty()
        fun number(kind: NotificationKind, periodId: UUID, field: String) = notif(kind, periodId).firstOrNull()?.values?.get(field) as Number?
        fun sum(kind: NotificationKind, periodId: UUID, field: String) = notif(kind, periodId).takeIf { it.isNotEmpty() }?.sumOf { (it.values[field] as Number).toInt() }
        fun indicator(kind: IndicatorKind, periodId: UUID) = snapshot.indicators[kind]?.get(periodId)
        fun lastChange(periodId: UUID): Instant? = (NotificationKind.entries.flatMap { notif(it, periodId) }.map { it.updatedAt ?: it.createdAt } +
            IndicatorKind.entries.mapNotNull { indicator(it, periodId) }.map { it.updatedAt ?: it.createdAt }).filterNotNull().maxOrNull()
        val count = SheetColumn("Quantidade", CellFormat.NUMBER, 12)
        val sector = SheetColumn("Unidade", width = 22)
        val totals = periods.map { p ->
            listOf(p.sector.name, number(NotificationKind.TOTAL, p.id, "totalQuantity"), number(NotificationKind.SELF, p.id, "notificationQuantity"),
                (number(NotificationKind.SELF, p.id, "notificationPercentage"))?.toDouble()?.div(100),
                number(NotificationKind.ADVERSE, p.id, "quantityCases"), number(NotificationKind.ADVERSE, p.id, "quantityNotifications"),
                sum(NotificationKind.CLASSIFICATION, p.id, "quantity"), sum(NotificationKind.DESCRIPTION, p.id, "descriptionQuantity"),
                sum(NotificationKind.PROFESSIONAL_CATEGORY, p.id, "quantity"), local(lastChange(p.id)))
        }
        fun column(index: Int) = totals.mapNotNull { (it[index] as Number?)?.toInt() }.takeIf { it.isNotEmpty() }?.sum()
        val hospital = listOf("Total do hospital", column(1), column(2), null, column(4), column(5), column(6), column(7), column(8), null)
        fun breakdown(kind: NotificationKind, label: String, name: (Map<String, Any>) -> String?, field: String) =
            SheetModel(label, listOf(sector, SheetColumn(label, width = 46), count), periods.flatMap { p ->
                notif(kind, p.id).sortedByDescending { (it.values[field] as Number).toInt() }.map { listOf(p.sector.name, name(it.values), it.values[field]) }
            })
        fun indicatorSheet(kind: IndicatorKind, label: String, fields: List<Pair<String, String>>) =
            SheetModel(label, listOf(sector) + fields.map { SheetColumn(it.second, CellFormat.PERCENT, 16) }, periods.mapNotNull { p ->
                indicator(kind, p.id)?.let { r -> listOf(p.sector.name) + fields.map { (f) -> r.values[f]?.div(100) } }
            })
        val title = MonthNames.title(month)
        val sheets = listOf(
            SheetModel("Notificações", listOf(sector, SheetColumn("Total de notificações", CellFormat.NUMBER, 14), SheetColumn("Auto-notificações", CellFormat.NUMBER, 14),
                SheetColumn("% de auto-notificação", CellFormat.PERCENT, 14), SheetColumn("Eventos adversos · casos", CellFormat.NUMBER, 14),
                SheetColumn("Eventos adversos · notificações", CellFormat.NUMBER, 14), SheetColumn("Soma por classificação", CellFormat.NUMBER, 14),
                SheetColumn("Soma por descrição", CellFormat.NUMBER, 14), SheetColumn("Soma por categoria profissional", CellFormat.NUMBER, 14),
                SheetColumn("Última alteração", CellFormat.DATE_TIME, 18)), totals + listOf(hospital),
                listOf("Lançamentos de $title · todas as unidades", "As três somas devem bater com o total de notificações da unidade.")),
            breakdown(NotificationKind.CLASSIFICATION, "Classificação", { snapshot.classifications[it["classificationId"] as UUID] }, "quantity"),
            breakdown(NotificationKind.DESCRIPTION, "Descrição", { it["description"] as String }, "descriptionQuantity"),
            breakdown(NotificationKind.PROFESSIONAL_CATEGORY, "Categoria profissional", { snapshot.categories[it["professionalCategoryId"] as UUID] }, "quantity"),
            indicatorSheet(IndicatorKind.COMPLIANCE, "Metas", listOf("completeWristband" to "Pulseira completa", "patientCommunication" to "Comunicação com o paciente",
                "medicationIdentified" to "Medicação identificada corretamente", "handHygieneAdherence" to "Adesão à higiene das mãos",
                "fallRiskAssessmentAdmission" to "Avaliação de risco de queda na admissão", "fallRiskAssessment" to "Avaliação de risco de queda diária",
                "pressureInjuryRiskAssessmentAdmission" to "Avaliação de risco de LP na admissão", "pressureInjuryRiskAssessment" to "Avaliação de risco de LP diária")),
            indicatorSheet(IndicatorKind.FALL_RISK, "Risco de queda", listOf("lowRisk" to "Baixo risco", "mediumRisk" to "Médio risco", "highRisk" to "Alto risco",
                "assessedOnAdmission" to "Avaliados na admissão")),
            indicatorSheet(IndicatorKind.PRESSURE_INJURY, "Risco de LP", listOf("notAssessed" to "Não avaliado", "lowRisk" to "Baixo risco", "moderateRisk" to "Risco moderado",
                "mediumRisk" to "Médio risco", "highRisk" to "Alto risco", "veryHigh" to "Risco muito alto", "assessedOnAdmission" to "Avaliados na admissão")),
        )
        val bytes = writer.write(sheets)
        audit.execute(RegisterAuditEntryInput(AuditAction.LAUNCH_EXPORT, "Lançamentos", "Exportou a planilha de lançamentos de $title (${periods.size} unidades)", month.monthValue, month.year))
        return bytes
    }
    private fun local(at: Instant?) = at?.atZone(ZoneId.of("America/Sao_Paulo"))?.toLocalDateTime()
}
