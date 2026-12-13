package com.nsp.dashboard.surgery.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.shared.domain.ConflictException
import com.nsp.dashboard.shared.domain.NotFoundException
import com.nsp.dashboard.surgery.domain.SurgeryCatalog
import com.nsp.dashboard.surgery.domain.SurgeryMonthDeletion
import com.nsp.dashboard.surgery.usecase.authorization.SurgeryAccessPolicy
import com.nsp.dashboard.surgery.usecase.port.SurgeryImportPeriodPort
import com.nsp.dashboard.surgery.usecase.port.SurgeryMonthDeletionPort
import com.nsp.dashboard.surgery.usecase.port.SurgeryRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.temporal.ChronoUnit
import java.util.UUID

data class SurgeryChecklistDeleted(val id: String, val competence: String, val sector: String?, val backupId: UUID)

/**
 * Apagar um checklist só, pela tela (só administrador: reusa `SURGERY_MONTH_DELETE`, sem migration). Guarda a cópia da linha em
 * `surgery_month_deletions` (competência e setor do checklist, `deleted_count` 1) e apaga na mesma transação, como o apagar mês.
 * Mês fechado do setor → 409 `PERIOD_CLOSED` (mesma checagem da carga e do desfazer carga). Auditoria só com id, competência e setor.
 */
@Component
class DeleteSurgeryChecklistUseCase(private val repository: SurgeryRepositoryPort, private val deletions: SurgeryMonthDeletionPort,
    private val periods: SurgeryImportPeriodPort, private val access: SurgeryAccessPolicy, private val audit: RegisterAuditEntryUseCase,
    private val clock: Clock) {
    @Transactional
    fun execute(id: String): SurgeryChecklistDeleted {
        val user = access.requireMonthDelete()
        val checklist = repository.get(id) ?: throw NotFoundException("Checklist", id, message = "Checklist não encontrado")
        if (checklist.sector != null && periods.closed(checklist.sector, checklist.competence, true))
            throw ConflictException("O mês ${checklist.competence} está fechado; este checklist não pode ser apagado.", "PERIOD_CLOSED")
        val backup = SurgeryMonthDeletion(UUID.randomUUID(), checklist.competence, checklist.sector, user.id, user.name, clock.instant().truncatedTo(ChronoUnit.MICROS))
        deletions.archiveAndDelete(backup, listOf(checklist.id))
        val label = checklist.sector?.let { SurgeryCatalog.sectors[it] }
        audit.execute(RegisterAuditEntryInput(AuditAction.DELETE, "Cirurgia Segura",
            "Apagou o checklist ${checklist.id} (${checklist.competence}, ${label ?: "sem setor"}); cópia guardada ${backup.id}",
            checklist.competence.takeLast(2).toInt(), checklist.competence.take(4).toInt(), label))
        return SurgeryChecklistDeleted(checklist.id, checklist.competence, checklist.sector, backup.id)
    }
}
