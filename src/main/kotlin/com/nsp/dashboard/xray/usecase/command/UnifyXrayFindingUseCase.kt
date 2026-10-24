package com.nsp.dashboard.xray.usecase.command

import com.nsp.dashboard.notifications.usecase.command.UnifyDescriptionsUseCase
import com.nsp.dashboard.xray.domain.*
import com.nsp.dashboard.xray.usecase.authorization.XrayAccessPolicy
import com.nsp.dashboard.xray.usecase.port.XrayRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/** Botão "Unificar" do achado de descrição duplicada: corrige os lançamentos e dá o achado como resolvido, sem anotação escrita. */
@Component
class UnifyXrayFindingUseCase(private val repository: XrayRepositoryPort, private val access: XrayAccessPolicy,
    private val unify: UnifyDescriptionsUseCase, private val treat: TreatXrayFindingUseCase) {
    @Transactional
    fun execute(id: UUID, name: String?): XrayTrack {
        access.requireAccess()
        val finding = repository.finding(id)?.finding ?: throw XrayMissing("Achado não encontrado")
        if (!finding.fp.startsWith("CADASTRO_DUPLICADO|description|")) throw XrayBadRequest("Só descrições duplicadas podem ser unificadas")
        val target = name?.trim().orEmpty()
        if (target.isEmpty()) throw XrayBadRequest("Escolha a grafia que vai ficar")
        val r = unify.execute(target)
        return treat.execute(id, TreatXrayFindingInput("resolvido", "Unificado em \"${r.name}\" pelo botão Unificar: ${r.renamed} ${if (r.renamed == 1) "lançamento renomeado" else "lançamentos renomeados"}, ${r.merged} ${if (r.merged == 1) "somado" else "somados"} a outro do mesmo mês."))
    }
}
