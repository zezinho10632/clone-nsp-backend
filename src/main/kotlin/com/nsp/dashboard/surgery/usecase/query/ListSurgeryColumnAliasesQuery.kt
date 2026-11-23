package com.nsp.dashboard.surgery.usecase.query

import com.nsp.dashboard.surgery.domain.SurgeryColumnAlias
import com.nsp.dashboard.surgery.usecase.authorization.SurgeryAccessPolicy
import com.nsp.dashboard.surgery.usecase.port.SurgeryColumnAliasPort
import org.springframework.stereotype.Component

@Component
class ListSurgeryColumnAliasesQuery(private val aliases: SurgeryColumnAliasPort, private val access: SurgeryAccessPolicy) {
    fun execute(): List<SurgeryColumnAlias> { access.requireImport(); return aliases.list().sortedBy { it.key } }
}
