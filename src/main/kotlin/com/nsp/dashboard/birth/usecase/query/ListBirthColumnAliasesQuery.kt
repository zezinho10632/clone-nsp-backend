package com.nsp.dashboard.birth.usecase.query

import com.nsp.dashboard.birth.domain.BirthColumnAlias
import com.nsp.dashboard.birth.usecase.authorization.BirthAccessPolicy
import com.nsp.dashboard.birth.usecase.port.BirthColumnAliasPort
import org.springframework.stereotype.Component

@Component
class ListBirthColumnAliasesQuery(private val aliases: BirthColumnAliasPort, private val access: BirthAccessPolicy) {
    fun execute(): List<BirthColumnAlias> { access.requireImport(); return aliases.list().sortedBy { it.key } }
}
