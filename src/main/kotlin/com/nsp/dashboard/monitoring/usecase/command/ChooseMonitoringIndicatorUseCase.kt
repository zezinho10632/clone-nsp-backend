package com.nsp.dashboard.monitoring.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.*
import com.nsp.dashboard.monitoring.domain.*
import com.nsp.dashboard.monitoring.usecase.authorization.MonitoringAccessPolicy
import com.nsp.dashboard.monitoring.usecase.port.MonitoringRepositoryPort
import com.nsp.dashboard.shared.domain.ValidationException
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.temporal.ChronoUnit
import java.util.UUID

data class ChooseMonitoringIndicatorResult(val choices: Map<String, MonitoringIndicatorChoice>, val result: MonitoringIndicatorResult)

/**
 * Pedido do Douglas (05/11/2026): a unidade escolhe, por meta (01, 02, 03, 05, 06, 07) e competência, o que vai ao Dashboard: a pergunta
 * (no lugar do % da meta inteira, nas 01-03; no lugar da pergunta diária, nas 06-07) ou, na 05, o % geral de adesão.
 * Mesmas permissões do envio/aprovação; unidade aprovada ou mês fechado não trocam. O Dashboard só muda na aprovação.
 */
@Component
class ChooseMonitoringIndicatorUseCase(private val repository: MonitoringRepositoryPort, private val access: MonitoringAccessPolicy,
    private val audit: RegisterAuditEntryUseCase, private val clock: Clock) {
    @Transactional
    fun execute(competence: String, sectorId: UUID, meta: String, questionKey: String?): ChooseMonitoringIndicatorResult {
        access.requireAny("SEND", "DISTRIBUTION_MANAGE")
        if (meta !in MonitoringMetas.choosable) throw ValidationException("meta", "Meta inválida para escolher o que vai ao Dashboard")
        val unit = access.unit(competence, sectorId, lock = true)
        access.requireUnitSend(unit)
        if (unit.approved != null) throw MonitoringUnitApprovedException()
        val fields = repository.fields()
        val sectorName = access.period(competence, sectorId).sector.name
        val profile = repository.sectorRules().of(sectorId, sectorName, competence).profile
        val question = questionKey?.let { key -> choice(fields.forProfile(profile), meta, key) }
        val current = repository.choices(listOf(unit.periodId))[unit.periodId].orEmpty()[meta]
        if (current?.questionKey != questionKey) {
            val user = access.user(); val period = access.period(competence, sectorId)
            val details = if (question == null) {
                repository.deleteChoice(unit.periodId, meta)
                "Voltou a usar o % da Meta $meta inteira no Dashboard de ${period.sector.name}"
            } else {
                repository.saveChoice(MonitoringIndicatorChoice(unit.periodId, meta, question.key, user.id, user.name, clock.instant().truncatedTo(ChronoUnit.MICROS)))
                "Escolheu a pergunta \"${question.text}\" da Meta $meta para o Dashboard de ${period.sector.name}"
            }
            audit.execute(RegisterAuditEntryInput(AuditAction.UPDATE, "MonitoringIndicatorChoice", details, period.month, period.year, period.sector.name))
        }
        val choices = repository.choices(listOf(unit.periodId))[unit.periodId].orEmpty()
        val entries = repository.entries(listOf(unit.periodId)).map { it.data }
        return ChooseMonitoringIndicatorResult(choices, MonitoringCalculations.calculate(entries, fields, choices.mapValues { it.value.questionKey }, mapOf(sectorId to profile)).result)
    }

    /** Texto e chave do que pode ser marcado: Meta 05 = % geral de adesão; 06/07 = perguntas do % (a admissão vai sozinha e é recusada); 01-03 = perguntas do %. */
    private fun choice(fields: MonitoringFields, meta: String, key: String): ChosenItem {
        if (meta == "05") return if (key == MonitoringMetas.hygieneChoice) ChosenItem(key, "% geral de adesão à higiene das mãos")
            else throw ValidationException("questionKey", "Na Meta 05 só o % geral de adesão pode ser marcado")
        if (key == MonitoringMetas.admissionQuestion[meta])
            throw ValidationException("questionKey", "A avaliação na admissão da Meta $meta já vai direto para o Dashboard e não pode ser escolhida no lugar da escala diária")
        val question = fields.metas.getValue(meta).find { it.key == key && it.active && it.percentage }
            ?: throw ValidationException("questionKey", "Esta pergunta não entra no % da Meta $meta")
        return ChosenItem(question.key, question.text)
    }
    private class ChosenItem(val key: String, val text: String)
}
