package com.nsp.dashboard.birth.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.shared.domain.NotFoundException
import com.nsp.dashboard.shared.spreadsheet.IGNORE_COLUMN
import com.nsp.dashboard.shared.spreadsheet.ImportColumnKey
import com.nsp.dashboard.birth.domain.BirthImportTargets
import com.nsp.dashboard.birth.usecase.authorization.BirthAccessPolicy
import com.nsp.dashboard.birth.usecase.port.BirthColumnAliasPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

/** Esquece uma coluna ensinada: nas próximas cargas ela volta a ser lida pelo reconhecimento de sempre. */
@Component
class ForgetBirthColumnAliasUseCase(private val aliases: BirthColumnAliasPort, private val access: BirthAccessPolicy,
    private val audit: RegisterAuditEntryUseCase) {
    @Transactional
    fun execute(key: String) {
        access.requireImport()
        val normalized = ImportColumnKey.of(key)
        val alias = aliases.list().firstOrNull { it.key == normalized } ?: throw NotFoundException("BirthColumnAlias",key,message = "Coluna ensinada não encontrada")
        aliases.delete(alias.key)
        val target = if (alias.target == IGNORE_COLUMN) "ignorar" else BirthImportTargets.label(alias.target)
        audit.execute(RegisterAuditEntryInput(AuditAction.DELETE,"Parto Seguro","Esqueceu a coluna ensinada \"${alias.title}\" → $target"))
    }
}
