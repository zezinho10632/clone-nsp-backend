package com.nsp.dashboard.migration.usecase.command

import com.nsp.dashboard.migration.domain.*
import com.nsp.dashboard.migration.usecase.port.MigrationSourcePort
import com.nsp.dashboard.organization.usecase.port.ImportOrganizationPort
import com.nsp.dashboard.identity.usecase.port.ImportIdentityPort
import com.nsp.dashboard.indicators.usecase.port.ImportIndicatorsPort
import com.nsp.dashboard.notifications.usecase.port.ImportNotificationsPort
import com.nsp.dashboard.audit.usecase.port.ImportAuditPort
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Component
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import java.nio.file.Path
import java.time.Clock
import java.time.temporal.ChronoUnit
import java.util.UUID

@Component
@Profile("migration & !dev & !test")
class LoadMigrationUseCase(private val source: MigrationSourcePort, private val organization: ImportOrganizationPort,
    private val identity: ImportIdentityPort, private val indicators: ImportIndicatorsPort,
    private val notifications: ImportNotificationsPort, private val audit: ImportAuditPort,
    transactionManager: PlatformTransactionManager, private val clock: Clock,
    private val surgery: com.nsp.dashboard.surgery.usecase.port.ImportSurgeryPort? = null,
    private val birth: com.nsp.dashboard.birth.usecase.port.ImportBirthPort? = null) {
    private val transaction = TransactionTemplate(transactionManager)
    fun execute(directory: Path, dryRun: Boolean = true): MigrationReport {
        val report = MigrationReport(dryRun)
        try {
            transaction.executeWithoutResult { status ->
                try {
                    val archive = source.read(directory)
                    report.notes.addAll(archive.notes)
                    archive.ignored.forEach { (table, count) -> report.tables[table] = Reconciliation(read = count, ignored = count) }
                    archive.rows.forEach { row -> report.tables.getOrPut(row.table) { Reconciliation() }.read++ }
                    MigrationRules.validate(archive)
                    identity.verifyPermissions(archive.permissions, archive.roles)
                    report.tables["permissions"] = Reconciliation(archive.permissions.size, existing = archive.permissions.size)
                    report.tables["role_permissions"] = Reconciliation(archive.roles.values.sumOf { it.size }, existing = archive.roles.values.sumOf { it.size })
                    val order = listOf("sectors", "periods", "classifications", "professional_categories", "users", "compliance_indicators", "fall_risk_assessments", "pressure_injury_risk_assessments", "notification_totals", "self_notifications", "notifications_by_classification", "notifications_by_description", "notifications_by_professional_category", "adverse_events", "notification_growth_rates", "audit_logs", "surgery_checklists", "birth_checklists")
                    require(archive.rows.all { it.table in order }) { "Tabela de importação desconhecida" }
                    order.forEach { table ->
                        val count = report.tables.getOrPut(table) { Reconciliation() }
                        archive.rows.filter { it.table == table }.forEach { row ->
                            val inserted = when (table) {
                                "sectors", "periods", "classifications", "professional_categories" -> organization.importRecord(table, row.values)
                                "users" -> identity.importRecord(table, row.values)
                                "compliance_indicators", "fall_risk_assessments", "pressure_injury_risk_assessments" -> indicators.importRecord(table, row.values)
                                "audit_logs" -> audit.importRecord(table, row.values)
                                "surgery_checklists" -> requireNotNull(surgery) { "Importador de cirurgia ausente" }.importRecord(row.values)
                                "birth_checklists" -> requireNotNull(birth) { "Importador de parto ausente" }.importRecord(row.values)
                                else -> notifications.importRecord(table, row.values)
                            }
                            if (inserted) count.inserted++ else count.existing++
                        }
                    }
                    if (report.tables.values.any { it.inserted > 0 }) {
                        // não observado: executor técnico explícito; não atribui a carga a usuário do acervo.
                        val summary = mapOf("id" to MigrationRules.deterministicId("migration:summary:" + archive.rows.map { "${it.table}:${it.values["id"]}" }.sorted().joinToString("|")),
                            "user_id" to UUID(0, 0), "user_email" to "migration@localhost", "user_name" to "Carregador de migração",
                            "period_month" to null, "period_year" to null, "sector_name" to null,
                            "action" to "LOG", "resource" to "Migration", "details" to "Carga de acervo concluída: ${archive.rows.size} registros conciliados",
                            "created_at" to clock.instant().truncatedTo(ChronoUnit.MICROS))
                        if (audit.importRecord("audit_logs", summary)) {
                            report.tables["audit_logs"]!!.inserted++
                            report.generatedAuditSummaries++
                        }
                    }
                    report.notes.add("Auditoria: uma entrada-resumo LOG/Migration com executor técnico (UUID zero); reexecução sem inserções não gera entrada nova.")
                    if (dryRun) status.setRollbackOnly()
                } catch (exception: Exception) {
                    status.setRollbackOnly()
                    report.divergences.add(exception.message ?: exception.javaClass.simpleName)
                }
            }
            report.committed = !dryRun && report.divergences.isEmpty()
        } catch (exception: Exception) {
            report.divergences.add(exception.message ?: exception.javaClass.simpleName)
        }
        return report
    }
}
