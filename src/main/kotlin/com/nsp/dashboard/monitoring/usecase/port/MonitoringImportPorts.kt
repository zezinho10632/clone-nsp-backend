package com.nsp.dashboard.monitoring.usecase.port

import com.nsp.dashboard.monitoring.domain.ImportSheet
import java.util.UUID

interface MonitoringWorkbookReaderPort {
    fun read(bytes: ByteArray): List<ImportSheet>
}

/** Nomes de unidade escritos nas planilhas que alguém já confirmou ("UTI PED" → UTI PEDIÁTRICA). */
interface MonitoringSectorAliasPort {
    fun aliases(): Map<String, UUID>
    fun save(key: String, sectorId: UUID)
}
