package com.nsp.dashboard.monitoring.usecase.query

import com.nsp.dashboard.monitoring.domain.*
import com.nsp.dashboard.monitoring.usecase.authorization.MonitoringAccessPolicy
import com.nsp.dashboard.monitoring.usecase.port.*
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import com.nsp.dashboard.shared.domain.SameName
import com.nsp.dashboard.shared.domain.ValidationException
import org.springframework.stereotype.Component
import java.util.UUID

data class MonitoringImportUnit(
    val source: String, val sectorId: UUID?, val sure: Boolean, val patients: Int, val hygiene: Int,
    val responsibleName: String?, val sent: Boolean,
)
data class MonitoringImportPreview(
    val fileName: String, val person: String?, val competence: String?, val patients: Int, val hygiene: Int,
    val units: List<MonitoringImportUnit>, val issues: List<ImportIssue>,
)

/** Lê a planilha e mostra o que entraria, sem gravar nada. */
@Component
class PreviewMonitoringImportQuery(
    private val access: MonitoringAccessPolicy, private val reader: MonitoringWorkbookReaderPort, private val repository: MonitoringRepositoryPort,
    private val aliases: MonitoringSectorAliasPort, private val organization: OrganizationLookupPort,
) {
    fun execute(bytes: ByteArray, fileName: String): MonitoringImportPreview {
        access.require("DISTRIBUTION_MANAGE")
        val sheets = reader.read(bytes)
        val fields = repository.fields()
        val sectors = organization.listSectors().filter { it.active }.map { it.id to it.name }
        val known = aliases.aliases()
        val sectorName: (String) -> String? = { source ->
            val match = SectorNameMatcher.match(source, sectors, known)
            sectors.find { it.first == match.sectorId }?.second
        }
        // A competência vem das datas da planilha; com ela já conhecida, relê com o perfil que a unidade tem nesse mês (regra em MonitoringProfiles).
        val first = MonitoringWorkbookImport.read(sheets, fields, fileName, sectorName = sectorName)
        val reading = first.competence?.let { MonitoringWorkbookImport.read(sheets, fields, fileName, it, sectorName) } ?: first
        MonitoringWorkbookImport.unusable(reading, sheets, fileName)?.let { throw ValidationException("file", it) }
        val distributions = reading.competence?.let(repository::distributions).orEmpty()
        val units = reading.units.map { source ->
            val match = SectorNameMatcher.match(source, sectors, known)
            val distribution = distributions.find { it.sectorId == match.sectorId }
            MonitoringImportUnit(source, match.sectorId, match.sure, reading.patients.count { it.unit == source }, reading.hygiene.count { it.unit == source },
                distribution?.responsible?.name, distribution?.sent != null)
        }.sortedBy { SameName.key(it.source) }
        return MonitoringImportPreview(fileName, reading.person, reading.competence, reading.patients.size, reading.hygiene.size, units, reading.issues)
    }
}
