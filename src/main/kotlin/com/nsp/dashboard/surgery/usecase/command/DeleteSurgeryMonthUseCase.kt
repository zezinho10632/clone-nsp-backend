package com.nsp.dashboard.surgery.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.shared.domain.ValidationException
import com.nsp.dashboard.surgery.domain.*
import com.nsp.dashboard.surgery.usecase.authorization.SurgeryAccessPolicy
import com.nsp.dashboard.surgery.usecase.port.SurgeryMonthDeletionPort
import com.nsp.dashboard.surgery.usecase.port.SurgeryRepositoryPort
import com.nsp.dashboard.shared.spreadsheet.MonthConfirmation
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.temporal.ChronoUnit
import java.util.UUID

data class SurgeryMonthDeleted(val count: SurgeryMonthCount, val deleted: Int, val backupId: UUID?)

/**
 * Apagar um mês pela tela (só administrador, V36), no lugar das migrations que zeravam mês à mão (V22, V29, V30).
 * `confirm` tem de ser o mês por extenso ("outubro de 2026", sem diferenciar maiúsculas, acentos e espaços); "2026-10" continua aceito. Antes de apagar guarda a cópia dos registros em `surgery_month_deletions`.
 */
@Component
class DeleteSurgeryMonthUseCase(private val repository: SurgeryRepositoryPort, private val deletions: SurgeryMonthDeletionPort,
    private val access: SurgeryAccessPolicy, private val audit: RegisterAuditEntryUseCase, private val clock: Clock) {
    @Transactional
    fun execute(competence: String, sector: String?, confirm: String?): SurgeryMonthDeleted {
        val user = access.requireMonthDelete()
        val month = SurgeryCompetence.requireCompetence(competence); val only = SurgeryCompetence.sector(sector)
        if (!MonthConfirmation.matches(confirm,month)) throw ValidationException("confirm","Para apagar, confirme digitando o mês (${MonthConfirmation.text(month)})")
        val rows = repository.list().filter(SurgeryFilter(month,month,only)::matches)
        val count = SurgeryMonthCount.of(month,only,rows)
        val backup = SurgeryMonthDeletion(UUID.randomUUID(),month,only,user.id,user.name,clock.instant().truncatedTo(ChronoUnit.MICROS))
        val deleted = if (rows.isEmpty()) 0 else deletions.archiveAndDelete(backup,rows.map { it.id })
        val label = only?.let { SurgeryCatalog.sectors.getValue(it) }
        audit.execute(RegisterAuditEntryInput(AuditAction.DELETE,"Cirurgia Segura",
            "Apagou o mês $month (${label ?: "todos os setores"}): $deleted checklists (${count.fromSheet} da planilha, ${count.fromScreen} da tela)${if (deleted > 0) "; cópia guardada ${backup.id}" else ""}",
            month.takeLast(2).toInt(),month.take(4).toInt(),label))
        return SurgeryMonthDeleted(count,deleted,backup.id.takeIf { deleted > 0 })
    }
}
