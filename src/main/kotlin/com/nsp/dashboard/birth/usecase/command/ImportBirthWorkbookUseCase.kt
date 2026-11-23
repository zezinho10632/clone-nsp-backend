package com.nsp.dashboard.birth.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.birth.domain.*
import com.nsp.dashboard.birth.usecase.authorization.BirthAccessPolicy
import com.nsp.dashboard.birth.usecase.port.*
import com.nsp.dashboard.shared.spreadsheet.ImportColumnChoices
import com.nsp.dashboard.shared.spreadsheet.ImportColumnsReading
import com.nsp.dashboard.shared.spreadsheet.ImportChangeCollector
import com.nsp.dashboard.shared.spreadsheet.ImportChangeList
import com.nsp.dashboard.shared.spreadsheet.ImportChangedChecklist
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.temporal.ChronoUnit
import java.util.UUID

data class BirthImportMonth(val competence: String, val created: Int, val updated: Int, val unchanged: Int, val skipped: Int)
/** `batchId` só na gravação (o ensaio não cria lote). `columns` = ensinar coluna (V36). */
data class BirthImportResult(val months: List<BirthImportMonth>, val issues: List<BirthImportIssue>,
    val columns: ImportColumnsReading = ImportColumnsReading.NONE, val batchId: UUID? = null,
    /** Os atualizados, com o que muda em cada um (hoje → planilha). Só para a tela: nunca vai para auditoria nem log. */
    val changes: ImportChangeList<ImportChangedChecklist> = ImportChangeList.none())

/** Iniciais da tela ou da migração podem ter pontos/espaços (E.T.E): compara sem eles e sem caixa. */
private fun initialsKey(v: String?) = v.orEmpty().filter { it.isLetterOrDigit() }.uppercase()

@Component
class ImportBirthWorkbookUseCase(private val reader: BirthWorkbookReaderPort, private val repository: BirthRepositoryPort,
    private val access: BirthAccessPolicy,
    private val audit: RegisterAuditEntryUseCase, private val clock: Clock,
    private val batches: BirthImportBatchPort, private val aliases: BirthColumnAliasPort) {
    /** `columns`: escolhas desta requisição (título ou chave normalizada → chave da pergunta ou "ignore"); gravadas só na carga. */
    @Transactional
    fun execute(bytes: ByteArray, fileName: String, dryRun: Boolean, columns: Map<String,String> = emptyMap()): BirthImportResult {
        val user = access.requireImport()
        val remembered = aliases.list().associateBy { it.key }
        val reading = reader.read(bytes,fileName,ImportColumnChoices(ImportColumnChoices.normalize(columns),remembered.mapValues { it.value.target }))
        val issues = reading.issues.toMutableList()
        val now = clock.instant().truncatedTo(ChronoUnit.MICROS)
        val batchId = if (dryRun) null else UUID.randomUUID().also { batches.create(BirthImportBatch(it,fileName.take(255),emptyList(),user.id,user.name,now)) }
        val existing = repository.list().toMutableList()
        val seen = mutableSetOf<String>()
        val changes = ImportChangeCollector<ImportChangedChecklist>()
        val months = reading.rows.groupBy { it.competence }.toSortedMap().map { (month, rows) ->
            var created = 0; var updated = 0; var unchanged = 0; var skipped = 0
            for (row in rows) {
                fun warn(message: String) { issues += BirthImportIssue(row.row ?: 0,message) }
                if (!seen.add(row.id)) { skipped++; warn("Linha repetida no arquivo; não carregada"); continue }
                // Checklists históricos (migração) têm id arbitrário: só casam por identidade clínica única (registro + data do parto + iniciais).
                val matches = existing.filter { !row.record.isNullOrEmpty() && it.record == row.record && it.birthDate == row.birthDate && initialsKey(it.initials) == initialsKey(row.initials) }
                val exact = existing.firstOrNull { it.id == row.id }
                if ((exact != null && exact.origin != "planilha") || matches.any { it.origin != "planilha" }) { skipped++; warn("Checklist lançado na tela preservado; linha não carregada"); continue }
                if (exact == null && matches.size > 1) { skipped++; warn("Mais de um checklist histórico correspondente; conferir antes de carregar"); continue }
                val old = exact ?: matches.singleOrNull()
                // V36: veio da planilha e alguém corrigiu na tela depois; a recarga não desfaz a correção (nem zera `details`).
                if (old?.screenEditedAt != null) { skipped++; warn("Checklist corrigido na tela depois da carga; mantido como está."); continue }
                val candidate = row.copy(id = old?.id ?: row.id)
                fun content(r: BirthChecklist) = listOf(r.competence,r.birthDate,r.collectionDate,r.submittedAt,r.initials,r.record,r.answers,r.details,r.multi,r.bloodLossMl,r.bloodLossIc)
                if (old != null && content(old) == content(candidate)) { unchanged++; continue }
                if (old == null) created++ else { updated++; changes.add(BirthChecklistDiff.ref(old,row.row)) { BirthChecklistDiff.changed(old,candidate,row.row) } }
                val saved = candidate.copy(userId = old?.userId ?: user.id, userName = old?.userName ?: user.name, responsible = user.name,
                    createdAt = old?.createdAt ?: now, updatedAt = now, updatedBy = user.name)
                existing.removeAll { it.id == saved.id }; existing += saved
                if (!dryRun) {
                    batches.record(batchId!!,BirthImportBatchItem(saved.id,if (old == null) BirthImportBatchAction.CREATED else BirthImportBatchAction.UPDATED,saved.competence,now))
                    repository.save(saved)
                }
            }
            BirthImportMonth(month,created,updated,unchanged,skipped)
        }
        var result = BirthImportResult(months,issues,
            reading.columns.copy(taught = reading.columns.taught.map { t -> remembered[t.key]?.takeIf { !t.explicit }?.let { t.copy(taughtAt = it.taughtAt,taughtByName = it.taughtByName) } ?: t }),
            batchId,changes.list())
        if (!dryRun) {
            batches.finish(batchId!!,months.map { BirthImportBatchMonth(it.competence,it.created,it.updated,it.unchanged,it.skipped) })
            val taught = result.columns.taught.filter { it.explicit }
            taught.forEach { aliases.save(BirthColumnAlias(it.key,it.target,it.title.take(500),user.id,user.name,now)) }
            result = result.copy(columns = result.columns.copy(taught = result.columns.taught.map { if (it.explicit) it.copy(taughtAt = now,taughtByName = user.name) else it }))
            audit.execute(RegisterAuditEntryInput(AuditAction.BIRTH_UPDATE,"Parto Seguro",
                "Carregou planilha: ${months.sumOf { it.created }} novos, ${months.sumOf { it.updated }} atualizados, ${months.sumOf { it.unchanged }} iguais" +
                    "${if (taught.isEmpty()) "" else "; ${taught.size} ${if (taught.size == 1) "coluna ensinada" else "colunas ensinadas"}"} (lote $batchId)"))
        }
        return result
    }
}
