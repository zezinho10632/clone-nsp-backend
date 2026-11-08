package com.nsp.dashboard.birth.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.birth.domain.BirthChecklist
import com.nsp.dashboard.birth.usecase.authorization.BirthAccessPolicy
import com.nsp.dashboard.birth.usecase.port.*
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.temporal.ChronoUnit

data class BirthImportMonth(val competence: String, val created: Int, val updated: Int, val unchanged: Int, val skipped: Int)
data class BirthImportResult(val months: List<BirthImportMonth>, val issues: List<BirthImportIssue>)

/** Iniciais da tela ou da migração podem ter pontos/espaços (E.T.E): compara sem eles e sem caixa. */
private fun initialsKey(v: String?) = v.orEmpty().filter { it.isLetterOrDigit() }.uppercase()

@Component
class ImportBirthWorkbookUseCase(private val reader: BirthWorkbookReaderPort, private val repository: BirthRepositoryPort,
    private val access: BirthAccessPolicy,
    private val audit: RegisterAuditEntryUseCase, private val clock: Clock) {
    @Transactional
    fun execute(bytes: ByteArray, fileName: String, dryRun: Boolean): BirthImportResult {
        val user = access.requireImport()
        val reading = reader.read(bytes,fileName)
        val issues = reading.issues.toMutableList()
        val existing = repository.list().toMutableList()
        val seen = mutableSetOf<String>()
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
                val candidate = row.copy(id = old?.id ?: row.id)
                fun content(r: BirthChecklist) = listOf(r.competence,r.birthDate,r.collectionDate,r.submittedAt,r.initials,r.record,r.answers,r.details,r.multi,r.bloodLossMl,r.bloodLossIc)
                if (old != null && content(old) == content(candidate)) { unchanged++; continue }
                if (old == null) created++ else updated++
                val now = clock.instant().truncatedTo(ChronoUnit.MICROS)
                val saved = candidate.copy(userId = old?.userId ?: user.id, userName = old?.userName ?: user.name, responsible = user.name,
                    createdAt = old?.createdAt ?: now, updatedAt = now, updatedBy = user.name)
                existing.removeAll { it.id == saved.id }; existing += saved
                if (!dryRun) repository.save(saved)
            }
            BirthImportMonth(month,created,updated,unchanged,skipped)
        }
        if (!dryRun) audit.execute(RegisterAuditEntryInput(AuditAction.BIRTH_UPDATE,"Parto Seguro",
            "Carregou planilha: ${months.sumOf { it.created }} novos, ${months.sumOf { it.updated }} atualizados, ${months.sumOf { it.unchanged }} iguais"))
        return BirthImportResult(months,issues)
    }
}
