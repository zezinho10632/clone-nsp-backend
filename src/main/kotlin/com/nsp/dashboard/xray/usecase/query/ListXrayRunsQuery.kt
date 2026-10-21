package com.nsp.dashboard.xray.usecase.query

import com.nsp.dashboard.xray.usecase.authorization.XrayAccessPolicy
import com.nsp.dashboard.xray.usecase.port.XrayRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

@Component
class ListXrayRunsQuery(private val repository: XrayRepositoryPort, private val access: XrayAccessPolicy) {
    @Transactional(readOnly = true)
    fun execute() = access.requireAccess().let { repository.listRuns() }
}
