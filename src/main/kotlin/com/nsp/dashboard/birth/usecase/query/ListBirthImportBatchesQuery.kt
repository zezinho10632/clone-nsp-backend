package com.nsp.dashboard.birth.usecase.query

import com.nsp.dashboard.birth.domain.BirthImportBatch
import com.nsp.dashboard.birth.usecase.authorization.BirthAccessPolicy
import com.nsp.dashboard.birth.usecase.port.BirthImportBatchPort
import org.springframework.stereotype.Component

/** Cargas gravadas, da mais recente para a mais antiga (até 200). */
@Component
class ListBirthImportBatchesQuery(private val batches: BirthImportBatchPort, private val access: BirthAccessPolicy) {
    fun execute(): List<BirthImportBatch> { access.requireImport(); return batches.list(200) }
}
