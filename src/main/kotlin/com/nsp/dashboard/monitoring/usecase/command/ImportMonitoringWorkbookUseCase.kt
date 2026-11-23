package com.nsp.dashboard.monitoring.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.*
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.query.GetUserReferenceQuery
import com.nsp.dashboard.monitoring.domain.*
import com.nsp.dashboard.monitoring.usecase.authorization.MonitoringAccessPolicy
import com.nsp.dashboard.monitoring.usecase.port.*
import com.nsp.dashboard.organization.usecase.command.CreatePeriodsInput
import com.nsp.dashboard.organization.usecase.command.CreatePeriodsUseCase
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import com.nsp.dashboard.shared.domain.SameName
import com.nsp.dashboard.shared.domain.ValidationException
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.temporal.ChronoUnit
import java.util.UUID

/**
 * @param authorId quem lançou no tablet (dono dos lançamentos).
 * @param units nome escrito na planilha → unidade cadastrada; o nome que não estiver aqui não é carregado.
 * @param collaboratorId responsável pelas unidades ainda não distribuídas quando o autor não é colaborador.
 * @param dryRun ensaio da prévia: conta o que é novo, o que muda e o que já está igual, sem gravar nada.
 */
data class ImportMonitoringWorkbookInput(
    val bytes: ByteArray, val fileName: String, val competence: String, val authorId: UUID,
    val units: Map<String, UUID>, val collaboratorId: UUID?, val dryRun: Boolean = false,
)
data class ImportUnitCount(val source: String, val created: Int, val updated: Int, val unchanged: Int, val skipped: Int, val filled: Int = 0)
data class ImportMonitoringWorkbookResult(val created: Int, val updated: Int, val unchanged: Int, val skipped: Int, val issues: List<ImportIssue>,
    val units: List<ImportUnitCount> = emptyList(), val filled: Int = 0)

@Component
class ImportMonitoringWorkbookUseCase(
    private val access: MonitoringAccessPolicy, private val reader: MonitoringWorkbookReaderPort, private val repository: MonitoringRepositoryPort,
    private val aliases: MonitoringSectorAliasPort, private val organization: OrganizationLookupPort, private val users: GetUserReferenceQuery,
    private val periods: CreatePeriodsUseCase,
    private val audit: RegisterAuditEntryUseCase, private val clock: Clock,
) {
    @Transactional
    fun execute(input: ImportMonitoringWorkbookInput): ImportMonitoringWorkbookResult {
        access.require("DISTRIBUTION_MANAGE")
        val month = MonitoringCompetence.parse(input.competence)
        val author = users.execute(input.authorId).also { if (!it.active) throw ValidationException("authorId", "Quem lançou precisa ser um usuário ativo") }
        val owner = MonitoringUser(author.id, author.name, author.email)
        val collaborator = input.collaboratorId?.let(users::execute)
        val fields = repository.fields()
        val sectorRules = repository.sectorRules()
        val reading = MonitoringWorkbookImport.read(reader.read(input.bytes), fields, input.fileName, input.competence) { source, competence ->
            input.units[source]?.let { sectorRules.of(it, organization.resolveSector(it).name, competence).profile } ?: MonitoringProfiles.standard
        }
        val issues = reading.issues.toMutableList()
        if (reading.units.none { it in input.units }) throw ValidationException("units", "Escolha ao menos uma unidade para carregar")
        val importer = access.user()
        val now = clock.instant().truncatedTo(ChronoUnit.MICROS)
        val dry = input.dryRun
        val counts = mutableListOf<ImportUnitCount>()
        for (source in reading.units) {
            var created = 0; var updated = 0; var unchanged = 0; var skipped = 0; var filled = 0
            fun count() { counts += ImportUnitCount(source, created, updated, unchanged, skipped, filled) }
            val patients = reading.patients.filter { it.unit == source }
            val hygiene = reading.hygiene.filter { it.unit == source }
            // Unidade fora do mapa = "Não carregar agora": fica para quando alguém souber qual é.
            val sectorId = input.units[source] ?: run {
                skipped += patients.size + hygiene.size
                issues += ImportIssue(null, null, source, null, "\"$source\" não foi carregada agora (${patients.size} pacientes e ${hygiene.size} observações)"); count(); null
            } ?: continue
            val sector = organization.resolveSector(sectorId)
            if (organization.listPeriods(sectorId, month.year).none { it.month == month.monthValue }) {
                // Mês ainda não aberto para a unidade: no ensaio, tudo é novo.
                if (dry) { created = patients.size + hygiene.size; count(); continue }
                periods.execute(CreatePeriodsInput(listOf(month.year), listOf(sectorId), month.monthValue, month.monthValue))
            }
            val period = access.period(input.competence, sectorId, lock = !dry)
            if (period.status.name == "CLOSED") {
                skipped += patients.size + hygiene.size
                issues += ImportIssue(null, null, source, null, "${sector.name} está com ${competenceLabel(input.competence)} fechado; nada desta unidade entrou", true); count(); continue
            }
            var unit = repository.distribution(period.id)
            if (unit == null) {
                val responsible = if (author.role == Role.COLLABORATOR) author else collaborator?.takeIf { it.role == Role.COLLABORATOR && it.active }
                    ?: if (dry) author else throw ValidationException("collaboratorId", "${sector.name} ainda não tem colaborador em ${competenceLabel(input.competence)}; escolha um colaborador responsável")
                unit = MonitoringDistribution(period.id, input.competence, sectorId, MonitoringUser(responsible.id, responsible.name, responsible.email))
            } else if (author.role == Role.COLLABORATOR && unit.responsible.id != author.id && author.id !in unit.extra) {
                // O colaborador precisa continuar vendo e corrigindo o que lançou numa unidade de outro colaborador.
                unit = unit.copy(extra = unit.extra + author.id)
            }
            if (!dry) {
                repository.saveDistribution(unit)
                if (!SameName.key(source).equals(SameName.key(sector.name))) aliases.save(SameName.key(source), sectorId)
            }
            // A unidade usa a configuração do seu perfil: resposta de pergunta que ela não tem (a planilha não sabia qual perfil) fica de fora.
            val view = fields.forProfile(sectorRules.of(sectorId, sector.name, input.competence).profile)
            var dropped = 0
            val drafts = patients.map { patient ->
                val answers = patient.answers.mapNotNull { (meta, values) ->
                    val known = view.metas[meta]?.map { it.key }.orEmpty().toSet()
                    dropped += values.keys.count { it !in known }
                    values.filterKeys { it in known }.takeIf { meta in view.metas }?.let { meta to it }
                }.toMap()
                MonitoringWorkbookImport.patientId(input.competence, sectorId, author.id, patient.record) to MonitoringEntryData("patient", input.competence, sectorId,
                    name = patient.name.take(160), record = patient.record, bed = patient.bed?.take(120), admissionDate = patient.admissionDate,
                    monitoringDate = patient.monitoringDate, answers = answers)
            } + MonitoringWorkbookImport.hygieneIds(input.competence, sectorId, author.id, hygiene).zip(hygiene) { id, item ->
                id to MonitoringEntryData("hygiene", input.competence, sectorId, monitoringDate = item.date, professional = item.professional, shift = item.shift,
                    adornment = item.adornment, technique = item.technique, moments = item.moments)
            }
            if (dropped > 0) issues += ImportIssue(null, null, source, null, "$dropped respostas de perguntas que ${sector.name} não tem não entraram")
            var touched = false
            for ((id, draft) in drafts) {
                if (!dry) repository.lockEntry(id)
                val old = repository.entry(id)
                if (old?.deleted == true) { skipped++; issues += ImportIssue(null, null, source, draft.label(), "Lançamento excluído no sistema; não foi recriado"); continue }
                // Recarga: o branco da planilha não apaga o que já está no sistema; só preenche o que estava em branco.
                val reload = old?.let { MonitoringWorkbookImport.reload(it.data, draft) }
                if (old != null && reload!!.data == old.data) { unchanged++; continue }
                val data = reload?.data ?: draft
                data.validate(view, old?.data)
                if (reload != null && reload.filled > 0) filled++
                if (dry) { if (old == null) created++ else updated++; continue }
                repository.saveEntry(MonitoringEntry(id, period.id, data, old?.createdBy ?: owner, old?.createdAt ?: now, owner, now, fieldsVersion = fields.version)); touched = true
                if (old == null) created++ else {
                    updated++
                    MonitoringCorrections.diff(old.data, data).forEach { change ->
                        repository.appendFix(MonitoringFix(UUID.randomUUID(), id, sectorId, sector.name, input.competence, data.label(), change.field, view.questionLabel(change.field),
                            change.before, change.after, "Planilha ${input.fileName} carregada de novo", unit.sent != null, importer.id, importer.name, importer.email, now), period.id)
                    }
                }
            }
            // Planilha que muda uma unidade aprovada a devolve para aprovação.
            if (touched && unit.approved != null) repository.saveDistribution(unit.copy(approved = null))
            count()
        }
        val created = counts.sumOf { it.created }; val updated = counts.sumOf { it.updated }
        val unchanged = counts.sumOf { it.unchanged }; val skipped = counts.sumOf { it.skipped }; val filled = counts.sumOf { it.filled }
        if (dry) return ImportMonitoringWorkbookResult(created, updated, unchanged, skipped, issues, counts, filled)
        audit.execute(RegisterAuditEntryInput(AuditAction.MONITORING_IMPORT, "MonitoringEntry",
            "Carregou a planilha \"${input.fileName}\" de ${author.name}: $created novos, $updated atualizados ($filled com respostas novas), $unchanged iguais, $skipped fora", month.monthValue, month.year, null))
        return ImportMonitoringWorkbookResult(created, updated, unchanged, skipped, issues, counts, filled)
    }
    private fun competenceLabel(competence: String) = competence.split('-').let { "${it[1]}/${it[0]}" }
}
