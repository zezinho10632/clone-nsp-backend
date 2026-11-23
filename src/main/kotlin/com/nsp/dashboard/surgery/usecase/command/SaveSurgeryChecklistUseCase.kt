package com.nsp.dashboard.surgery.usecase.command

import com.nsp.dashboard.surgery.domain.*
import com.nsp.dashboard.surgery.usecase.port.SurgeryRepositoryPort
import com.nsp.dashboard.surgery.usecase.authorization.SurgeryAccessPolicy
import com.nsp.dashboard.shared.domain.AccessDeniedException
import com.nsp.dashboard.shared.domain.NotFoundException
import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.temporal.ChronoUnit
import java.util.UUID

@Component
class SaveSurgeryChecklistUseCase(private val repository: SurgeryRepositoryPort, private val access: SurgeryAccessPolicy,
    private val audit: RegisterAuditEntryUseCase, private val clock: Clock) {
    @Transactional
    fun execute(id: String?, input: SurgeryInput): SurgeryChecklist {
        val user = access.requireChecklist()
        val validated = SurgeryRules.validate(input)
        val old = id?.let { repository.get(it) ?: throw NotFoundException("Checklist", it, message = "Checklist não encontrado") }
        val v = if (old != null && input.initials == old.initials) validated.copy(initials = old.initials) else validated
        if (old != null && !access.visible(user,old.userId)) throw AccessDeniedException(message = "Só quem lançou ou o gestor altera este checklist")
        val now = clock.instant().truncatedTo(ChronoUnit.MICROS)
        val rec = (old ?: SurgeryChecklist("C" + now.toEpochMilli().toString(36) + UUID.randomUUID().toString().replace("-", "").take(8), v.procedureDate!!.take(7), "sistema", userId = user.id, userName = user.name, createdAt = now))
            .copy(competence = v.procedureDate!!.take(7), sector = v.sector, unit = v.unit, procedureDate = v.procedureDate,
                admissionDate = v.admissionDate, collectionDate = v.collectionDate, initials = v.initials, record = v.record,
                answers = v.answers.mapValues { it.value!! }, updatedAt = now, updatedBy = if (old != null) user.name else null,
                // Corrigido na tela um checklist que veio da planilha: a recarga passa a mantê-lo como está (V36).
                screenEditedAt = if (old?.origin == "planilha") now else old?.screenEditedAt)
        repository.save(rec)
        val states = SurgeryCatalog.moments.joinToString(", ") { "${it.acronym}: ${SurgeryRules.momentState(rec,it.id).state}" }
        val sector = SurgeryCatalog.sectors[rec.sector]
        audit.execute(RegisterAuditEntryInput(if (old == null) AuditAction.SURGERY_CREATE else AuditAction.SURGERY_UPDATE,
            "Cirurgia Segura", "$sector · ${rec.unit} · $states", rec.competence.takeLast(2).toInt(), rec.competence.take(4).toInt(), sector))
        return rec
    }
}
