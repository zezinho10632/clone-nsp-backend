package com.nsp.dashboard.birth.usecase.command

import com.nsp.dashboard.birth.domain.*
import com.nsp.dashboard.birth.usecase.port.BirthRepositoryPort
import com.nsp.dashboard.birth.usecase.authorization.BirthAccessPolicy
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
class SaveBirthChecklistUseCase(private val repository: BirthRepositoryPort, private val access: BirthAccessPolicy,
    private val audit: RegisterAuditEntryUseCase, private val clock: Clock) {
    @Transactional
    fun execute(id: String?, input: BirthInput): BirthChecklist {
        val user = access.requireChecklist()
        val validated = BirthRules.validate(input)
        val old = id?.let { repository.get(it) ?: throw NotFoundException("Checklist",it,message = "Checklist não encontrado") }
        val v = if (old != null && input.initials == old.initials) validated.copy(initials = old.initials) else validated
        if (old != null && !access.visible(user,old.userId)) throw AccessDeniedException(message = "Só quem lançou ou o gestor altera este checklist")
        val now = clock.instant().truncatedTo(ChronoUnit.MICROS)
        val rec = (old ?: BirthChecklist("P" + now.toEpochMilli().toString(36) + UUID.randomUUID().mostSignificantBits.toULong().toString(36).take(4),
            v.birthDate!!.take(7),"sistema",userId = user.id,userName = user.name,responsible = user.name,createdAt = now))
            .copy(competence = v.birthDate!!.take(7),birthDate = v.birthDate,collectionDate = v.collectionDate,
                initials = v.initials,record = v.record,answers = v.answers.mapValues { it.value!! },
                details = v.details.mapValues { it.value as String },multi = v.multi,
                bloodLossMl = v.bloodLossMl as Double?,bloodLossIc = v.bloodLossIc as Double?,
                updatedAt = now,updatedBy = if (old != null) user.name else null,
                // Corrigido na tela um checklist que veio da planilha: a recarga passa a mantê-lo como está (V36).
                screenEditedAt = if (old?.origin == "planilha") now else old?.screenEditedAt)
        repository.save(rec)
        val fill = BirthRules.fillScore(rec)
        val day = rec.birthDate!!.split('-').reversed().joinToString("/")
        audit.execute(RegisterAuditEntryInput(if (old == null) AuditAction.BIRTH_CREATE else AuditAction.BIRTH_UPDATE,
            "Parto Seguro","Parto em $day · ${fill.done} de ${fill.total} itens preenchidos",rec.competence.takeLast(2).toInt(),rec.competence.take(4).toInt()))
        return rec
    }
}
