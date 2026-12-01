package com.nsp.dashboard.monitoring.usecase.query

import com.nsp.dashboard.monitoring.domain.*
import com.nsp.dashboard.monitoring.usecase.authorization.MonitoringAccessPolicy
import com.nsp.dashboard.monitoring.usecase.port.*
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import com.nsp.dashboard.shared.domain.SameName
import com.nsp.dashboard.shared.domain.ValidationException
import com.nsp.dashboard.shared.spreadsheet.ImportColumnChoices
import com.nsp.dashboard.shared.spreadsheet.ImportColumnsReading
import org.springframework.stereotype.Component
import java.util.UUID

data class MonitoringImportUnit(
    val source: String, val sectorId: UUID?, val sure: Boolean, val patients: Int, val hygiene: Int,
    val responsibleName: String?, val sent: Boolean,
)
data class MonitoringImportPreview(
    val fileName: String, val person: String?, val competence: String?, val patients: Int, val hygiene: Int,
    val units: List<MonitoringImportUnit>, val issues: List<ImportIssue>,
    val columns: ImportColumnsReading = ImportColumnsReading.NONE, val columnLabels: Map<String, String> = emptyMap(),
)

/** Lê a planilha e mostra o que entraria, sem gravar nada. */
@Component
class PreviewMonitoringImportQuery(
    private val access: MonitoringAccessPolicy, private val reader: MonitoringWorkbookReaderPort, private val repository: MonitoringRepositoryPort,
    private val aliases: MonitoringSectorAliasPort, private val organization: OrganizationLookupPort,
    private val columnAliases: MonitoringColumnAliasPort,
) {
    fun execute(bytes: ByteArray, fileName: String, columns: Map<String, String> = emptyMap()): MonitoringImportPreview {
        access.require("DISTRIBUTION_MANAGE")
        val sheets = reader.read(bytes)
        val fields = repository.fields()
        val sectors = organization.listSectors().filter { it.active }.map { it.id to it.name }
        val known = aliases.aliases()
        val sectorRules = repository.sectorRules()
        // Unidade da planilha que não casa com nenhuma cadastrada segue o perfil padrão.
        val profileOf: (String, String) -> String = { source, competence ->
            val match = SectorNameMatcher.match(source, sectors, known)
            sectors.find { it.first == match.sectorId }?.let { sectorRules.of(it.first, it.second, competence).profile } ?: MonitoringProfiles.standard
        }
        // A competência vem das datas da planilha; com ela já conhecida, relê com o perfil que a unidade tem nesse mês (regra em MonitoringSectorRules).
        val remembered = columnAliases.list()
        val choices = ImportColumnChoices(ImportColumnChoices.normalize(columns), remembered.associate { it.key to it.target })
        val first = MonitoringWorkbookImport.read(sheets, fields, fileName, profileOf = profileOf, choices = choices)
        val reading = first.competence?.let { MonitoringWorkbookImport.read(sheets, fields, fileName, it, profileOf, choices) } ?: first
        MonitoringWorkbookImport.unusable(reading, sheets, fileName)?.let { throw ValidationException("file", it) }
        val distributions = reading.competence?.let(repository::distributions).orEmpty()
        val units = reading.units.map { source ->
            val match = SectorNameMatcher.match(source, sectors, known)
            val distribution = distributions.find { it.sectorId == match.sectorId }
            MonitoringImportUnit(source, match.sectorId, match.sure, reading.patients.count { it.unit == source }, reading.hygiene.count { it.unit == source },
                distribution?.responsible?.name, distribution?.sent != null)
        }.sortedBy { SameName.key(it.source) }
        val taught = reading.columns.taught.map { t ->
            if (t.explicit) t else remembered.firstOrNull { it.key == t.key }?.let { t.copy(taughtAt = it.taughtAt, taughtByName = it.taughtByName) } ?: t }
        return MonitoringImportPreview(fileName, reading.person, reading.competence, reading.patients.size, reading.hygiene.size, units, reading.issues,
            reading.columns.copy(taught = taught), MonitoringColumnTargets.labels(fields, reading.columns))
    }
}
