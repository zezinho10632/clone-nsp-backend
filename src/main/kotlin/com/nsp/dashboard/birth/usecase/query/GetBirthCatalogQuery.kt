package com.nsp.dashboard.birth.usecase.query

import com.nsp.dashboard.birth.domain.BirthCatalog
import com.nsp.dashboard.birth.usecase.authorization.BirthAccessPolicy
import org.springframework.stereotype.Component

@Component
class GetBirthCatalogQuery(private val access: BirthAccessPolicy) {
    fun execute(): BirthCatalog { access.requireChecklist(); return BirthCatalog }
}
