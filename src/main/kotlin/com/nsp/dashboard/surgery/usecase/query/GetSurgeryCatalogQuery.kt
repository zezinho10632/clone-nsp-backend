package com.nsp.dashboard.surgery.usecase.query

import com.nsp.dashboard.surgery.domain.SurgeryCatalog
import com.nsp.dashboard.surgery.usecase.authorization.SurgeryAccessPolicy
import org.springframework.stereotype.Component

@Component
class GetSurgeryCatalogQuery(private val access: SurgeryAccessPolicy) {
    fun execute(): SurgeryCatalog { access.requireChecklist(); return SurgeryCatalog }
}
