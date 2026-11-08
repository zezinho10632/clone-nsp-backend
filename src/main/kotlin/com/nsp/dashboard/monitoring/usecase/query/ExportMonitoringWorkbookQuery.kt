package com.nsp.dashboard.monitoring.usecase.query

import com.nsp.dashboard.monitoring.domain.*
import com.nsp.dashboard.monitoring.usecase.authorization.MonitoringAccessPolicy
import com.nsp.dashboard.monitoring.usecase.port.MonitoringRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Component
class ExportMonitoringWorkbookQuery(
    private val snapshot: ReadMonitoringSnapshotQuery,
    private val repository: MonitoringRepositoryPort,
    private val access: MonitoringAccessPolicy,
    private val clock: Clock,
) {
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun execute(competence: String): MonitoringWorkbook {
        access.require("PANEL_VIEW")
        val month = MonitoringCompetence.parse(competence)
        val source = snapshot.execute(competence)
        // Defesa adicional: nenhum adaptador pode deixar exclusões entrarem na exportação.
        val entries = source.entries.filterNot { it.deleted }
        val data = source.copy(entries = entries, units = source.units.map { unit ->
            if (source.entries.none { it.deleted && it.periodId == unit.distribution.periodId }) unit else {
                val active = entries.filter { it.periodId == unit.distribution.periodId }.map { it.data }
                unit.copy(progress = MonitoringCalculations.progress(active, source.fields, unit.distribution.quotas, unit.sector.name, competence),
                    calculation = MonitoringCalculations.calculate(active, source.fields, profiles = mapOf(unit.sector.id to MonitoringProfiles.of(unit.sector.name, competence))))
            }
        })
        val panel = monitoringPanel(data)
        val versions = repository.fieldVersions(data.entries.map { it.fieldsVersion }.toSet())
        val generatedAt = local(clock.instant())
        val author = access.user().name
        val patients = panel.records.filter { it.entry.data.kind == "patient" }
        val hygiene = panel.records.filter { it.entry.data.kind == "hygiene" }
        val patientCalculations = patients.associate { it.entry.id to MonitoringCalculations.calculate(listOf(it.entry.data), data.fields, profiles = mapOf(it.unit.sector.id to MonitoringProfiles.of(it.unit.sector.name, competence))) }
        // Cada lançamento é rotulado pela configuração do perfil da sua unidade (as unidades neonatais têm perguntas próprias).
        val sectorNames = data.units.associate { it.distribution.periodId to it.sector.name }
        fun configFor(entry: MonitoringEntry) = (versions[entry.fieldsVersion] ?: data.fields).forSector(sectorNames[entry.periodId].orEmpty(), competence)
        val sheets = mutableListOf(summary(panel, generatedAt.format(dateTime), author, month.format(monthTitle)))
        MonitoringMetas.patient.forEach { meta ->
            // Uma chave renomeada pode ter mais de um rótulo no mês. Cada resposta
            // ocupa a coluna do rótulo da sua versão, sem perder o texto histórico.
            fun label(entry: MonitoringEntry, key: String): String =
                configFor(entry).metas[meta]?.find { it.key == key }?.text
                    ?: data.fields.forSector(sectorNames[entry.periodId].orEmpty(), competence).metas[meta]?.find { it.key == key }?.text ?: key
            val questions = (data.fields.metas.getValue(meta).map { it.key to it.text } +
                patients.flatMap { record -> record.entry.data.answers[meta].orEmpty().keys.map { it to label(record.entry, it) } }).distinct()
            val columns = patientColumns + MonitoringWorkbookColumn("Não se aplica à meta") + questions.map { (key, text) ->
                MonitoringWorkbookColumn(if (questions.count { it.first == key } > 1) "$text [$key]" else text, width = 42)
            } + MonitoringWorkbookColumn("Conformidade", MonitoringWorkbookFormat.PERCENT) + authorshipColumns
            val rows = patients.map { record ->
                val entry = record.entry
                val patient = entry.data
                val calculation = patientCalculations.getValue(entry.id)
                listOf(record.unit.sector.name, record.unit.distribution.responsible.name, patient.name, patient.record,
                    patient.bed, patient.admissionDate, patient.monitoringDate, if (patient.notApplicable[meta] == true) "SIM" else "") +
                    questions.map { (key, text) -> patient.answers[meta]?.get(key).takeIf { label(entry, key) == text } } +
                    listOf(fraction(calculation.metas.getValue(meta).percent), entry.createdBy.name, local(entry.createdAt), entry.updatedBy.name, local(entry.updatedAt))
            }
            sheets += MonitoringWorkbookSheet("Meta $meta · ${metaNames.getValue(meta)}".take(31), columns, rows)
        }
        sheets += MonitoringWorkbookSheet("Higiene das mãos",
            listOf("Unidade", "Responsável", "Profissional", "Turno", "Adorno", "Técnica").map { MonitoringWorkbookColumn(it) } +
                MonitoringMetas.moments.map { MonitoringWorkbookColumn(MonitoringMetas.momentLabels.getValue(it), width = 42) } +
                listOf(MonitoringWorkbookColumn("Conformidade", MonitoringWorkbookFormat.PERCENT), MonitoringWorkbookColumn("Lançado por"),
                    MonitoringWorkbookColumn("Lançado em", MonitoringWorkbookFormat.DATE_TIME)),
            hygiene.map { record ->
                val entry = record.entry
                val observation = entry.data
                listOf(record.unit.sector.name, record.unit.distribution.responsible.name, observation.professional, observation.shift, observation.adornment, observation.technique) +
                    MonitoringMetas.moments.map { observation.moments[it] } +
                    listOf(fraction(MonitoringCalculations.calculate(listOf(observation), data.fields, profiles = mapOf(record.unit.sector.id to MonitoringProfiles.of(record.unit.sector.name, competence))).hygiene.total.percent), entry.createdBy.name, local(entry.createdAt))
            })
        sheets += MonitoringWorkbookSheet("Correções",
            listOf("Unidade", "Paciente", "Meta", "Pergunta", "Antes", "Depois", "Motivo", "Depois do envio", "Quem", "E-mail").map { MonitoringWorkbookColumn(it, width = 36) } +
                MonitoringWorkbookColumn("Quando", MonitoringWorkbookFormat.DATE_TIME),
            data.fixes.map { listOf(it.sector, it.patient, fixScope(it.field), it.question, it.before, it.after, it.reason, if (it.afterSend) "SIM" else "NÃO", it.userName, it.userEmail, local(it.at)) })
        return MonitoringWorkbook(month, generatedAt, author, data.units.size, patients.size, hygiene.size, sheets)
    }

    private fun summary(panel: MonitoringPanel, generated: String, author: String, month: String): MonitoringWorkbookSheet {
        val data = panel.snapshot
        val columns = listOf("Unidade", "Responsável", "Situação").map { MonitoringWorkbookColumn(it, width = 40) } +
            MonitoringWorkbookColumn("Pacientes lançados", MonitoringWorkbookFormat.NUMBER) +
            MonitoringMetas.patient.flatMap { meta -> listOf(MonitoringWorkbookColumn("Meta $meta · Lançados / exigidos"), MonitoringWorkbookColumn("Meta $meta · Conformidade", MonitoringWorkbookFormat.PERCENT)) } +
            listOf(MonitoringWorkbookColumn("Higiene · Lançadas / exigidas"), MonitoringWorkbookColumn("Higiene · Conformidade", MonitoringWorkbookFormat.PERCENT))
        val rows: MutableList<List<Any?>> = data.units.map { unit ->
            val entries = data.entries.filter { it.periodId == unit.distribution.periodId }
            val progress = unit.progress
            val calculation = unit.calculation
            val status = unit.distribution.sent?.let { "Enviada em ${local(it.at).format(dateTime)} por ${it.byName}" }
                ?: if (entries.isEmpty()) "Não iniciada" else "Em andamento"
            listOf(unit.sector.name, unit.distribution.responsible.name, status, entries.count { it.data.kind == "patient" }) +
                (MonitoringMetas.patient + "05").flatMap { meta ->
                    val quota = progress.metas.getValue(meta)
                    listOf("${quota.done} / ${quota.quota}", fraction(calculation.metas.getValue(meta).percent))
                }
        }.toMutableList()
        rows.add(listOf("Total do hospital", "", "", data.entries.count { it.data.kind == "patient" }) +
            (MonitoringMetas.patient + "05").flatMap { meta ->
                val done = data.units.sumOf { it.progress.metas.getValue(meta).done }
                listOf("$done / ${data.units.sumOf { it.distribution.quotas.getValue(meta) }}", fraction(panel.calculation.metas.getValue(meta).percent))
            })
        return MonitoringWorkbookSheet("Resumo", columns, rows, listOf("Monitoramento das metas · $month", "Gerado em $generated por $author") +
            if (data.units.isEmpty()) listOf("Nenhuma unidade distribuída") else emptyList())
    }

    private fun local(at: Instant) = at.atZone(ZoneId.of("America/Sao_Paulo")).toLocalDateTime()
    private fun fraction(percent: Double?) = percent?.div(100.0)

    companion object {
        private val dateTime = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
        private val monthTitle = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.forLanguageTag("pt-BR"))
        /** Campo interno da correção (ex.: `answers.01.pulseira`, `deleted`) no nome que o hospital lê. */
        internal fun fixScope(field: String): String {
            val meta = Regex("^(?:answers|notApplicable)\\.(\\d{2})").find(field)?.groupValues?.get(1)
            return when {
                meta != null -> "Meta ${MonitoringMetas.display(meta)} · ${metaNames[meta] ?: ""}".trimEnd(' ', '·')
                field == "deleted" -> "Lançamento"
                field.startsWith("moments.") || field in setOf("professional", "shift", "adornment", "technique") -> "Meta 05 · Higiene das mãos"
                else -> "Dados do paciente"
            }
        }
        private val metaNames = mapOf("01" to "Identificação", "02" to "Comunicação", "03" to "Medicação", "06" to "Queda", "07" to "Lesão por pressão", "71" to "Cuidados específicos")
        private val patientColumns = listOf("Unidade", "Responsável", "Paciente", "Registro", "Leito").map { MonitoringWorkbookColumn(it) } +
            listOf(MonitoringWorkbookColumn("Data de admissão", MonitoringWorkbookFormat.DATE), MonitoringWorkbookColumn("Data do monitoramento", MonitoringWorkbookFormat.DATE))
        private val authorshipColumns = listOf(MonitoringWorkbookColumn("Lançado por"), MonitoringWorkbookColumn("Lançado em", MonitoringWorkbookFormat.DATE_TIME),
            MonitoringWorkbookColumn("Alterado por"), MonitoringWorkbookColumn("Alterado em", MonitoringWorkbookFormat.DATE_TIME))
    }
}
