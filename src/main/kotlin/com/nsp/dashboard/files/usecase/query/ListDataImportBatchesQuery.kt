package com.nsp.dashboard.files.usecase.query

import com.nsp.dashboard.files.domain.DataImportBatch
import com.nsp.dashboard.files.usecase.port.DataImportBatchPort
import org.springframework.stereotype.Component

/** Cargas gravadas (planilha mensal e lista do ano), da mais recente para a mais antiga (até 200). */
@Component
class ListDataImportBatchesQuery(private val batches: DataImportBatchPort) {
    fun execute(): List<DataImportBatch> = batches.list(200)
}
