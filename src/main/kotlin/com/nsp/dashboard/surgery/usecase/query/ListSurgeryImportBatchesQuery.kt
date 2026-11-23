package com.nsp.dashboard.surgery.usecase.query

import com.nsp.dashboard.surgery.domain.SurgeryImportBatch
import com.nsp.dashboard.surgery.usecase.authorization.SurgeryAccessPolicy
import com.nsp.dashboard.surgery.usecase.port.SurgeryImportBatchPort
import org.springframework.stereotype.Component

/** Cargas gravadas, da mais recente para a mais antiga (até 200). */
@Component
class ListSurgeryImportBatchesQuery(private val batches: SurgeryImportBatchPort, private val access: SurgeryAccessPolicy) {
    fun execute(): List<SurgeryImportBatch> { access.requireImport(); return batches.list(200) }
}
