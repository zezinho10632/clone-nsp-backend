package com.nsp.dashboard.surgery.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.shared.domain.NotFoundException
import com.nsp.dashboard.shared.spreadsheet.IGNORE_COLUMN
import com.nsp.dashboard.shared.spreadsheet.ImportColumnKey
import com.nsp.dashboard.surgery.domain.SurgeryFormsQuestions
import com.nsp.dashboard.surgery.usecase.authorization.SurgeryAccessPolicy
import com.nsp.dashboard.surgery.usecase.port.SurgeryColumnAliasPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

/** Esquece uma coluna ensinada: nas próximas cargas ela volta a ser lida pelo reconhecimento de sempre. */
@Component
class ForgetSurgeryColumnAliasUseCase(private val aliases: SurgeryColumnAliasPort, private val access: SurgeryAccessPolicy,
    private val audit: RegisterAuditEntryUseCase) {
    @Transactional
    fun execute(key: String) {
        access.requireImport()
        val normalized = ImportColumnKey.of(key)
        val alias = aliases.list().firstOrNull { it.key == normalized } ?: throw NotFoundException("SurgeryColumnAlias",key,message = "Coluna ensinada não encontrada")
        aliases.delete(alias.key)
        val target = if (alias.target == IGNORE_COLUMN) "ignorar" else SurgeryFormsQuestions.label(alias.target)
        audit.execute(RegisterAuditEntryInput(AuditAction.DELETE,"Cirurgia Segura","Esqueceu a coluna ensinada \"${alias.title}\" → $target"))
    }
}
