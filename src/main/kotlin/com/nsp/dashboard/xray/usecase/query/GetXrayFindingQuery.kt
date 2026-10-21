package com.nsp.dashboard.xray.usecase.query

import com.nsp.dashboard.xray.domain.*
import com.nsp.dashboard.xray.usecase.authorization.XrayAccessPolicy
import com.nsp.dashboard.xray.usecase.port.XrayRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Component
class GetXrayFindingQuery(private val repository: XrayRepositoryPort, private val access: XrayAccessPolicy) {
    @Transactional(readOnly = true)
    fun execute(id: UUID): XrayFindingHistory {
        access.requireAccess()
        val f = repository.finding(id) ?: throw XrayMissing("Achado não encontrado")
        return XrayFindingHistory(f, repository.tracks(listOf(f.finding.fp))[f.finding.fp], repository.occurrences(f.finding.fp).map { it to repository.run(it.runId)!!.createdAt }, repository.events(fp = f.finding.fp))
    }
}
