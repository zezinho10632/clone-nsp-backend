package com.nsp.dashboard.birth.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.birth.domain.*
import com.nsp.dashboard.birth.usecase.authorization.BirthAccessPolicy
import com.nsp.dashboard.birth.usecase.port.BirthMonthDeletionPort
import com.nsp.dashboard.birth.usecase.port.BirthRepositoryPort
import com.nsp.dashboard.shared.domain.ValidationException
import com.nsp.dashboard.shared.spreadsheet.MonthConfirmation
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.temporal.ChronoUnit
import java.util.UUID

data class BirthMonthDeleted(val count: BirthMonthCount, val deleted: Int, val backupId: UUID?)

/**
 * Apagar um mês pela tela (só administrador, V36), no lugar das migrations que zeravam mês à mão (V27, V28).
 * `confirm` tem de ser o mês por extenso ("outubro de 2026", sem diferenciar maiúsculas, acentos e espaços); "2026-10" continua aceito. Antes de apagar guarda a cópia dos registros em `birth_month_deletions`.
 */
@Component
class DeleteBirthMonthUseCase(private val repository: BirthRepositoryPort, private val deletions: BirthMonthDeletionPort,
    private val access: BirthAccessPolicy, private val audit: RegisterAuditEntryUseCase, private val clock: Clock) {
    @Transactional
    fun execute(competence: String, confirm: String?): BirthMonthDeleted {
        val user = access.requireMonthDelete()
        val month = BirthCompetence.requireCompetence(competence)
        if (!MonthConfirmation.matches(confirm,month)) throw ValidationException("confirm","Para apagar, confirme digitando o mês (${MonthConfirmation.text(month)})")
        val rows = repository.list().filter(BirthFilter(month,month)::matches)
        val count = BirthMonthCount.of(month,rows)
        val backup = BirthMonthDeletion(UUID.randomUUID(),month,user.id,user.name,clock.instant().truncatedTo(ChronoUnit.MICROS))
        val deleted = if (rows.isEmpty()) 0 else deletions.archiveAndDelete(backup,rows.map { it.id })
        audit.execute(RegisterAuditEntryInput(AuditAction.DELETE,"Parto Seguro",
            "Apagou o mês $month: $deleted checklists (${count.fromSheet} da planilha, ${count.fromScreen} da tela)${if (deleted > 0) "; cópia guardada ${backup.id}" else ""}",
            month.takeLast(2).toInt(),month.take(4).toInt()))
        return BirthMonthDeleted(count,deleted,backup.id.takeIf { deleted > 0 })
    }
}
