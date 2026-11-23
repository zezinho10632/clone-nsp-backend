package com.nsp.dashboard.surgery.usecase.command

import com.nsp.dashboard.surgery.usecase.authorization.SurgeryAccessPolicy
import com.nsp.dashboard.surgery.usecase.port.*
import com.nsp.dashboard.shared.domain.ValidationException
import com.nsp.dashboard.shared.spreadsheet.ImportColumnChoices
import com.nsp.dashboard.shared.spreadsheet.ImportColumnsReading
import com.nsp.dashboard.shared.spreadsheet.ImportChangeCollector
import com.nsp.dashboard.shared.spreadsheet.ImportChangeList
import com.nsp.dashboard.shared.spreadsheet.ImportChangedChecklist
import com.nsp.dashboard.surgery.domain.*
import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.*
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.temporal.ChronoUnit
import java.util.UUID

data class SurgeryImportMonth(val competence: String, val created: Int, val updated: Int, val unchanged: Int, val skipped: Int)
data class SurgeryImportSector(val sector: String, val label: String, val rows: Int)
/** `batchId` só na gravação (o ensaio não cria lote). `columns` = ensinar coluna (V36). */
data class SurgeryImportResult(val months: List<SurgeryImportMonth>, val issues: List<SurgeryImportIssue>, val sectors: List<SurgeryImportSector> = emptyList(),
    val columns: ImportColumnsReading = ImportColumnsReading.NONE, val batchId: UUID? = null,
    /** Os atualizados, com o que muda em cada um (hoje → planilha). Só para a tela: nunca vai para auditoria nem log. */
    val changes: ImportChangeList<ImportChangedChecklist> = ImportChangeList.none())

@Component
class ImportSurgeryWorkbookUseCase(private val reader: SurgeryWorkbookReaderPort, private val repository: SurgeryRepositoryPort,
    private val access: SurgeryAccessPolicy, private val periods: SurgeryImportPeriodPort,
    private val audit: RegisterAuditEntryUseCase, private val clock: Clock,
    private val batches: SurgeryImportBatchPort, private val aliases: SurgeryColumnAliasPort) {
    /** `columns`: escolhas desta requisição (título ou chave normalizada → chave da pergunta ou "ignore"); gravadas só na carga. */
    @Transactional
    fun execute(bytes: ByteArray, fileName: String, dryRun: Boolean, sector: String? = null, columns: Map<String,String> = emptyMap()): SurgeryImportResult {
        val user = access.requireImport()
        val only = sector?.trim()?.uppercase()?.ifEmpty { null }
        if (only != null && only !in SurgeryCatalog.sectors) throw ValidationException("sector","Setor inválido: use HH ou CC")
        val remembered = aliases.list().associateBy { it.key }
        val reading = reader.read(bytes,fileName,ImportColumnChoices(ImportColumnChoices.normalize(columns),remembered.mapValues { it.value.target }))
        val now = clock.instant().truncatedTo(ChronoUnit.MICROS)
        val issues = reading.issues.toMutableList()
        val sectors = reading.rows.groupingBy { it.sector!! }.eachCount().map { (code,n) -> SurgeryImportSector(code,SurgeryCatalog.sectors.getValue(code),n) }.sortedBy { it.sector }
        // Filtro de setor: as linhas de outro setor são puladas, com um aviso só por setor.
        val others = sectors.filter { only != null && it.sector != only }
        others.forEach { issues += SurgeryImportIssue(0,"${it.rows} ${if (it.rows == 1) "linha" else "linhas"} de ${it.label.uppercase()} ${if (it.rows == 1) "pulada" else "puladas"}") }
        val batchId = if (dryRun) null else UUID.randomUUID().also { batches.create(SurgeryImportBatch(it,fileName.take(255),only,emptyList(),user.id,user.name,now)) }
        // Só o estado anterior à carga participa da reconciliação, tanto no ensaio quanto na gravação.
        val existing = repository.list()
        val reconciled = mutableSetOf<String>()
        val rowIds = reading.rows.map { it.id }.toSet()
        val seen = mutableSetOf<String>()
        val changes = ImportChangeCollector<ImportChangedChecklist>()
        val months = reading.rows.filter { only == null || it.sector == only }.groupBy { it.competence }.toSortedMap().map { (month, rows) ->
            var created = 0; var updated = 0; var unchanged = 0; var skipped = 0
            for (row in rows) {
                fun warn(message: String) { issues += SurgeryImportIssue(row.row ?: 0,message) }
                if (!seen.add(row.id)) { skipped++; warn("Linha repetida no arquivo; não carregada"); continue }
                if (periods.closed(row.sector!!,month,!dryRun)) { skipped++; warn("Mês fechado; linha não carregada"); continue }
                // Historical JSON has arbitrary IDs and no timestamp. Reconcile only a unique clinical identity.
                // Planilha anual (id "A…"): as iniciais podem diferir das do Forms; vale setor+registro+data do procedimento.
                val annual = row.id.startsWith("A")
                val matches = existing.filter { !row.record.isNullOrEmpty() && it.sector == row.sector && it.record == row.record && it.procedureDate == row.procedureDate && (annual || it.initials == row.initials) }
                val exact = existing.firstOrNull { it.id == row.id && it.id !in reconciled }
                // Reserva ids exatos para suas próprias linhas, inclusive quando um histórico tem id arbitrário.
                val available = matches.filter { it.id !in reconciled && (it.id == row.id || it.id !in rowIds) }
                if (matches.any { it.origin != "planilha" }) { skipped++; warn("Checklist lançado na tela preservado; linha não carregada"); continue }
                if (exact == null && available.size > 1) { skipped++; warn("Mais de um checklist histórico correspondente; conferir antes de carregar"); continue }
                val old = exact ?: available.singleOrNull()
                if (old != null) reconciled += old.id
                // V36: veio da planilha e alguém corrigiu na tela depois; a recarga não desfaz a correção.
                if (old?.screenEditedAt != null) { skipped++; warn("Checklist corrigido na tela depois da carga; mantido como está."); continue }
                val candidate = row.copy(id = old?.id ?: row.id)
                fun content(r: SurgeryChecklist) = listOf(r.competence,r.sector,r.unit,r.procedureDate,r.admissionDate,r.collectionDate,r.initials,r.record,r.answers,r.invalidDates,r.collaborators)
                if (old != null && content(old) == content(candidate)) { unchanged++; continue }
                if (old == null) created++ else { updated++; changes.add(SurgeryChecklistDiff.ref(old,row.row)) { SurgeryChecklistDiff.changed(old,candidate,row.row) } }
                val saved = candidate.copy(userId = old?.userId ?: user.id, userName = old?.userName,
                    createdAt = old?.createdAt ?: now, updatedAt = now, updatedBy = user.name)
                if (!dryRun) {
                    batches.record(batchId!!,SurgeryImportBatchItem(saved.id,if (old == null) SurgeryImportBatchAction.CREATED else SurgeryImportBatchAction.UPDATED,saved.competence,now))
                    repository.save(saved)
                }
            }
            SurgeryImportMonth(month,created,updated,unchanged,skipped)
        }
        var result = SurgeryImportResult(months,issues,sectors,
            reading.columns.copy(taught = reading.columns.taught.map { t -> remembered[t.key]?.takeIf { !t.explicit }?.let { t.copy(taughtAt = it.taughtAt,taughtByName = it.taughtByName) } ?: t }),
            batchId,changes.list())
        if (!dryRun) {
            batches.finish(batchId!!,months.map { SurgeryImportBatchMonth(it.competence,it.created,it.updated,it.unchanged,it.skipped) })
            // Escolhas desta carga ficam lembradas para as próximas (chave do título → pergunta ou ignorar).
            val taught = result.columns.taught.filter { it.explicit }
            taught.forEach { aliases.save(SurgeryColumnAlias(it.key,it.target,it.title.take(500),user.id,user.name,now)) }
            result = result.copy(columns = result.columns.copy(taught = result.columns.taught.map { if (it.explicit) it.copy(taughtAt = now,taughtByName = user.name) else it }))
            audit.execute(RegisterAuditEntryInput(AuditAction.SURGERY_UPDATE,"Cirurgia Segura",
                "Carregou planilha: ${months.sumOf { it.created }} novos, ${months.sumOf { it.updated }} atualizados, ${months.sumOf { it.unchanged }} iguais" +
                    "${if (taught.isEmpty()) "" else "; ${taught.size} ${if (taught.size == 1) "coluna ensinada" else "colunas ensinadas"}"} (lote $batchId)"))
        }
        return result
    }
}
