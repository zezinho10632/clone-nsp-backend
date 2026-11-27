package com.nsp.dashboard.monitoring.domain

import com.nsp.dashboard.shared.domain.ValidationException
import com.nsp.dashboard.shared.domain.DomainException
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

class MonitoringClosedException : DomainException("MONITORING_PERIOD_CLOSED", "Competência fechada")
class MonitoringReasonException : DomainException("MONITORING_REASON_REQUIRED", "Informe uma justificativa com pelo menos 5 letras e no máximo 300 caracteres")

object MonitoringCompetence {
    fun parse(value: String): YearMonth {
        if (!Regex("\\d{4}-(0[1-9]|1[0-2])").matches(value)) throw ValidationException("competence", "Use AAAA-MM")
        val month = YearMonth.parse(value)
        if (month.year !in 2000..2100) throw ValidationException("competence", "Ano deve estar entre 2000 e 2100")
        return month
    }
}

data class MonitoringUser(val id: UUID, val name: String, val email: String)
data class MonitoringSent(val at: Instant, val by: UUID, val byName: String, val done: Int, val quota: Int)
/**
 * Reunião de 26/10/2026: o envio do colaborador vai para "Aprovar monitoramento" e só a aprovação grava os indicadores
 * do Dashboard. Correção depois de aprovado tira a aprovação (o Dashboard fica com o que foi aprovado até aprovar de novo).
 */
data class MonitoringApproval(val at: Instant, val by: UUID, val byName: String)
/** Pergunta que a unidade escolheu para representar a meta no Dashboard naquela competência (tabela própria, fora do jsonb da distribuição). */
data class MonitoringIndicatorChoice(val periodId: UUID, val meta: String, val questionKey: String, val by: UUID, val byName: String, val at: Instant)
class MonitoringUnitApprovedException : DomainException("MONITORING_UNIT_APPROVED", "Unidade já aprovada: a escolha da pergunta do Dashboard só muda antes da aprovação (corrigir um lançamento devolve a unidade para aprovação)")
data class MonitoringDistribution(
    val periodId: UUID, val competence: String, val sectorId: UUID, val responsible: MonitoringUser,
    val quotas: Map<String, Int> = MonitoringMetas.defaultQuotas,
    val extra: Set<UUID> = emptySet(), val sent: MonitoringSent? = null, val approved: MonitoringApproval? = null,
    val hygieneResponsible: MonitoringUser? = null,
) {
    fun validate() {
        MonitoringCompetence.parse(competence)
        if (quotas.keys != MonitoringMetas.all.toSet() || (quotas as Map<*, *>).values.any { it !is Int || it !in 0..200 })
            throw ValidationException("quotas", "Informe as seis metas com quantidades de 0 a 200")
    }
}

/** Conteúdo recebido do aparelho; autoria e horários nunca vêm do cliente. */
data class MonitoringEntryData(
    val kind: String, val competence: String, val sectorId: UUID,
    val name: String? = null, val record: String? = null, val bed: String? = null,
    val admissionDate: LocalDate? = null, val monitoringDate: LocalDate? = null,
    val answers: Map<String, Map<String, String>> = emptyMap(),
    val notApplicable: Map<String, Boolean> = emptyMap(),
    val professional: String? = null, val shift: String? = null, val adornment: String? = null,
    val moments: Map<String, String> = emptyMap(), val technique: String? = null,
) {
    fun validate(config: MonitoringFields, previous: MonitoringEntryData? = null) {
        MonitoringCompetence.parse(competence)
        fun invalid(field: String): Nothing = throw ValidationException(field, "Valor inválido")
        if (kind !in setOf("patient", "hygiene")) invalid("kind")
        // Mapas vindos de formulários também precisam rejeitar valores nulos em seus elementos.
        if ((answers as Map<*, *>).any { (key, values) -> key !is String || values !is Map<*, *> || values.any { it.key !is String || it.value !is String } }) invalid("answers")
        if ((moments as Map<*, *>).any { it.key !is String || it.value !is String }) invalid("moments")
        if ((notApplicable as Map<*, *>).any { it.key !is String || it.value !is Boolean }) invalid("notApplicable")
        if (kind == "patient") {
            if (name.isNullOrBlank() || name.length > 160) invalid("name")
            if (record.isNullOrBlank() || record.length > 120) invalid("record")
            if ((bed?.length ?: 0) > 120) invalid("bed")
            // `config` é a visão do perfil da unidade (MonitoringFields.forSector): a Meta 7.1 só existe no perfil neonatal.
            if (answers.keys.any { it !in config.metas.keys } || notApplicable.keys.any { it !in config.metas.keys }) invalid("answers")
            answers.forEach { (meta, values) -> values.forEach { (key, value) ->
                val question = config.metas.getValue(meta).find { it.key == key } ?: invalid("answers.$meta.$key")
                if (value.isNotEmpty() && previous?.answers?.get(meta)?.get(key) != value && !question.accepts(value)) invalid("answers.$meta.$key")
            } }
            if (professional != null || shift != null || adornment != null || technique != null || moments.isNotEmpty()) invalid("kind")
        } else {
            if (professional != null && professional !in MonitoringMetas.professionals) invalid("professional")
            if (shift != null && shift !in MonitoringMetas.shifts) invalid("shift")
            if (adornment != null && adornment !in setOf("SIM", "NÃO")) invalid("adornment")
            if (technique != null && technique !in MonitoringMetas.techniques) invalid("technique")
            if (moments.any { (key, value) -> key !in MonitoringMetas.moments || value !in MonitoringMetas.actions }) invalid("moments")
            if (name != null || record != null || bed != null || admissionDate != null || answers.isNotEmpty() || notApplicable.isNotEmpty()) invalid("kind")
        }
    }
    /** 03/11/2026: dados de pacientes gravados e ativos concluem toda meta aplicável, mesmo em branco.
     * Entradas excluídas são retiradas pelo repositório antes dos cálculos.
     */
    fun metaDone(meta: String, config: MonitoringFields): Boolean = kind == "patient" && meta in config.metas && notApplicable[meta] != true
    /** 03/11/2026: observação de higiene gravada e ativa conta como concluída, mesmo em branco, exceto em UTI (tipo da unidade em MonitoringSectorRules),
     * onde segue profissional, turno, adorno, técnica e ao menos um momento.
     */
    fun hygieneDone(intensiveCare: Boolean) = kind == "hygiene" &&
        (!intensiveCare || professional != null && shift != null && adornment != null && technique != null && moments.isNotEmpty())
    fun label() = if (kind == "patient") name.orEmpty() else "Observação · $professional"
    fun flattened(): Map<String, String?> = linkedMapOf(
        "name" to name, "record" to record, "bed" to bed, "admissionDate" to admissionDate?.toString(), "monitoringDate" to monitoringDate?.toString(),
        "professional" to professional, "shift" to shift, "adornment" to adornment, "technique" to technique,
    ) + answers.flatMap { (meta, values) -> values.map { (key, value) -> "answers.$meta.$key" to value.takeIf { it.isNotEmpty() } } }.toMap() +
        (MonitoringMetas.patient + MonitoringMetas.careMeta).associate { "notApplicable.$it" to (notApplicable[it] == true).toString() } +
        moments.mapKeys { "moments.${it.key}" }
}

data class MonitoringEntry(
    val id: UUID, val periodId: UUID, val data: MonitoringEntryData,
    val createdBy: MonitoringUser, val createdAt: Instant, val updatedBy: MonitoringUser, val updatedAt: Instant,
    val deleted: Boolean = false, val fieldsVersion: Long,
    /** Do ÚLTIMO envio: veio da fila do aparelho (feito sem internet) e o horário em que foi feito no aparelho. */
    val offline: Boolean = false, val deviceAt: Instant? = null,
)
/** Uma linha da leitura de uso do modo offline: lançamentos não excluídos de uma pessoa numa unidade. */
data class MonitoringOfflineUsageRow(val sectorId: UUID, val sectorName: String, val userId: UUID, val userName: String, val total: Int, val offline: Int)
data class MonitoringFix(
    val id: UUID, val entryId: UUID, val sectorId: UUID, val sector: String, val competence: String,
    val patient: String, val field: String, val question: String, val before: String?, val after: String?,
    val reason: String?, val afterSend: Boolean, val userId: UUID, val userName: String, val userEmail: String, val at: Instant,
)
object MonitoringCorrections {
    fun needsReason(user: UUID, sent: Boolean, entry: MonitoringEntry?) = entry != null && (sent || entry.createdBy.id != user)
    fun requireReason(required: Boolean, reason: String?) {
        if (!required && reason.isNullOrBlank()) return
        if ((required || reason != null) && (reason == null || reason.count(Char::isLetter) < 5 || reason.length > 300)) throw MonitoringReasonException()
    }
    fun diff(before: MonitoringEntryData, after: MonitoringEntryData): List<MonitoringChange> {
        val old = before.flattened(); val new = after.flattened()
        return (old.keys + new.keys).distinct().filter { old[it] != new[it] }.map { MonitoringChange(it, old[it], new[it]) }
    }
}
data class MonitoringChange(val field: String, val before: String?, val after: String?)
