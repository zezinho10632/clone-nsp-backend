package com.nsp.dashboard.surgery.usecase.command

import com.nsp.dashboard.surgery.usecase.authorization.SurgeryAccessPolicy
import com.nsp.dashboard.surgery.usecase.port.*
import com.nsp.dashboard.shared.domain.ValidationException
import com.nsp.dashboard.surgery.domain.SurgeryCatalog
import com.nsp.dashboard.surgery.domain.SurgeryChecklist
import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.*
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

data class SurgeryImportMonth(val competence: String, val created: Int, val updated: Int, val unchanged: Int, val skipped: Int)
data class SurgeryImportSector(val sector: String, val label: String, val rows: Int)
data class SurgeryImportResult(val months: List<SurgeryImportMonth>, val issues: List<SurgeryImportIssue>, val sectors: List<SurgeryImportSector> = emptyList())

@Component
class ImportSurgeryWorkbookUseCase(private val reader: SurgeryWorkbookReaderPort, private val repository: SurgeryRepositoryPort,
    private val access: SurgeryAccessPolicy, private val periods: SurgeryImportPeriodPort,
    private val audit: RegisterAuditEntryUseCase, private val clock: Clock) {
    @Transactional
    fun execute(bytes: ByteArray, fileName: String, dryRun: Boolean, sector: String? = null): SurgeryImportResult {
        val user = access.requireImport()
        val only = sector?.trim()?.uppercase()?.ifEmpty { null }
        if (only != null && only !in SurgeryCatalog.sectors) throw ValidationException("sector","Setor inválido: use HH ou CC")
        val reading = reader.read(bytes,fileName)
        val issues = reading.issues.toMutableList()
        val sectors = reading.rows.groupingBy { it.sector!! }.eachCount().map { (code,n) -> SurgeryImportSector(code,SurgeryCatalog.sectors.getValue(code),n) }.sortedBy { it.sector }
        // Filtro de setor: as linhas de outro setor são puladas, com um aviso só por setor.
        val others = sectors.filter { only != null && it.sector != only }
        others.forEach { issues += SurgeryImportIssue(0,"${it.rows} ${if (it.rows == 1) "linha" else "linhas"} de ${it.label.uppercase()} ${if (it.rows == 1) "pulada" else "puladas"}") }
        // Só o estado anterior à carga participa da reconciliação, tanto no ensaio quanto na gravação.
        val existing = repository.list()
        val reconciled = mutableSetOf<String>()
        val rowIds = reading.rows.map { it.id }.toSet()
        val seen = mutableSetOf<String>()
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
                val candidate = row.copy(id = old?.id ?: row.id)
                fun content(r: SurgeryChecklist) = listOf(r.competence,r.sector,r.unit,r.procedureDate,r.admissionDate,r.collectionDate,r.initials,r.record,r.answers,r.invalidDates,r.collaborators)
                if (old != null && content(old) == content(candidate)) { unchanged++; continue }
                if (old == null) created++ else updated++
                val saved = candidate.copy(userId = old?.userId ?: user.id, userName = old?.userName,
                    createdAt = old?.createdAt ?: clock.instant(), updatedAt = clock.instant(), updatedBy = user.name)
                if (!dryRun) repository.save(saved)
            }
            SurgeryImportMonth(month,created,updated,unchanged,skipped)
        }
        if (!dryRun) audit.execute(RegisterAuditEntryInput(AuditAction.SURGERY_UPDATE,"Cirurgia Segura",
            "Carregou planilha: ${months.sumOf { it.created }} novos, ${months.sumOf { it.updated }} atualizados, ${months.sumOf { it.unchanged }} iguais"))
        return SurgeryImportResult(months,issues,sectors)
    }
}
