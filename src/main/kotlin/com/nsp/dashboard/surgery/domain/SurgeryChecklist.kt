package com.nsp.dashboard.surgery.domain

import com.nsp.dashboard.shared.domain.ValidationException
import java.time.Instant
import java.util.Locale
import java.util.UUID

data class SurgeryChecklist(
    val id: String, val competence: String, val origin: String,
    val sector: String? = null, val unit: String? = null,
    val procedureDate: String? = null, val admissionDate: String? = null, val collectionDate: String? = null,
    val initials: String? = null, val record: String? = null, val answers: Map<String, String> = emptyMap(),
    val userId: UUID? = null, val userName: String? = null, val updatedBy: String? = null,
    val createdAt: Instant? = null, val updatedAt: Instant? = null,
    val invalidDates: Any? = null, val sheet: String? = null, val row: Int? = null,
    val collaborators: Map<String, String> = emptyMap(),
    /** Veio da planilha e foi corrigido na tela depois (V36): a recarga não o substitui mais. */
    val screenEditedAt: Instant? = null,
) {
    val momentStates: Map<String,String> get() = SurgeryCatalog.moments.associate { it.id to SurgeryRules.momentState(this,it.id).state }
    val complete: Boolean get() = SurgeryRules.isComplete(this)
    val score: SurgeryScore get() = SurgeryRules.recordScore(this)
    /** De onde vieram as perguntas: planilha do Forms (id "P…"), planilha anual (id "A…") ou tela (qualquer origem que não seja planilha). */
    val form: SurgeryForm get() = if (origin != "planilha") SurgeryForm.SCREEN else if (id.startsWith("A")) SurgeryForm.ANNUAL else SurgeryForm.FORMS
    val displayUserName: String? get() = userName?.ifEmpty { null } ?: if (origin == "planilha") "Planilha 2026" else null
}
data class SurgeryInput(val sector: String? = null, val unit: String? = null, val procedureDate: String? = null,
    val admissionDate: String? = null, val collectionDate: String? = null, val initials: String? = null,
    val record: String? = null, val answers: Map<String, String?> = emptyMap())
data class SurgeryMomentState(val done: Int, val total: Int, val state: String)
data class SurgeryScore(val yes: Int, val base: Int, val pct: Double?) { val failures get() = base - yes }
enum class SurgeryForm { SCREEN, FORMS, ANNUAL }
/** Como uma resposta conta na conformidade. UNFILLED só existe a partir de [SurgeryRules.UNFILLED_FROM] e só em pergunta que o formulário do checklist traz; antes, vazio fica fora e o texto vira NÃO. */
enum class SurgeryAnswerKind { YES, NO, NOT_APPLICABLE, UNFILLED, BLANK }
object SurgeryRules {
    /** Resposta própria "NÃO PREENCHIDO" (pedido do Douglas, 14/12/2026). */
    const val UNFILLED = "NÃO PREENCHIDO"
    /** Primeira competência da regra nova: Conformidade = SIM ÷ (Total − NÃO SE APLICA), com vazio e NÃO PREENCHIDO contados à parte. */
    const val UNFILLED_FROM = "2026-11"
    fun unfilledRule(competence: String) = competence >= UNFILLED_FROM
    /** A pergunta existe no formulário de onde o checklist veio? Na tela, todas; na planilha, só as que o leitor daquela planilha lê. */
    fun inForm(r: SurgeryChecklist, key: String) = when (r.form) {
        SurgeryForm.SCREEN -> true
        SurgeryForm.FORMS -> key in SurgeryFormsQuestions.keys
        SurgeryForm.ANNUAL -> key in SurgeryAnnualQuestions.keys
    }
    /**
     * Decisão A (14/12/2026): "Não preenchido" vale só para pergunta de conformidade que existe no formulário e ficou sem resposta
     * (ou veio como o texto "NÃO PREENCHIDO", que a carga também grava nas colunas ensinadas). Pergunta que o formulário não traz, e as de
     * perfil (`info`), mantêm vazio fora.
     */
    fun kindOf(r: SurgeryChecklist, q: SurgeryQuestion): SurgeryAnswerKind {
        val value = r.answers[q.key]
        return when {
            value == "SIM" -> SurgeryAnswerKind.YES
            value == "NÃO" -> SurgeryAnswerKind.NO
            value == "NÃO SE APLICA" -> SurgeryAnswerKind.NOT_APPLICABLE
            q.kind == "conf" && unfilledRule(r.competence) && (value == UNFILLED || inForm(r, q.key)) -> SurgeryAnswerKind.UNFILLED
            value == UNFILLED -> SurgeryAnswerKind.NO
            else -> SurgeryAnswerKind.BLANK
        }
    }
    // JavaScript Math.round, rather than banker's rounding.
    fun pct(yes: Int, base: Int): Double? = if (base == 0) null else Math.round((yes.toDouble() / base * 100) * 10) / 10.0
    fun momentState(r: SurgeryChecklist, id: String): SurgeryMomentState {
        val qs = SurgeryCatalog.moments.first { it.id == id }.questions.filter { it.applies(r.answers) }
        val done = qs.count { !r.answers[it.key].isNullOrEmpty() }
        return SurgeryMomentState(done, qs.size, if (done == 0) "pendente" else if (done == qs.size) "completo" else "parcial")
    }
    fun isComplete(r: SurgeryChecklist) = SurgeryCatalog.moments.all { momentState(r, it.id).state == "completo" }
    fun recordScore(r: SurgeryChecklist, moment: String? = null): SurgeryScore {
        val kinds = SurgeryCatalog.questions.filter { it.kind == "conf" && (moment == null || it.moment == moment) && it.applies(r.answers) }.map { kindOf(r, it) }
        val yes = kinds.count { it == SurgeryAnswerKind.YES }
        val base = kinds.count { it == SurgeryAnswerKind.YES || it == SurgeryAnswerKind.NO || it == SurgeryAnswerKind.UNFILLED }
        return SurgeryScore(yes, base, pct(yes, base))
    }
    fun validate(input: SurgeryInput): SurgeryInput {
        fun fail(field: String, message: String): Nothing = throw ValidationException(field, message)
        if (input.sector == null || input.sector !in SurgeryCatalog.sectors) fail("sector", "Escolha o setor: Hospital do Homem ou Centro Cirúrgico")
        val unit = input.unit.orEmpty().trim().uppercase(Locale.ROOT)
        if (unit.isEmpty() || unit.length > 40) fail("unit", "Informe a unidade de origem do paciente")
        val day = Regex("\\d{4}-\\d{2}-\\d{2}")
        if (!day.matches(input.procedureDate.orEmpty())) fail("procedureDate", "Informe a data do procedimento")
        for (date in listOf(input.admissionDate, input.collectionDate)) if (!date.isNullOrEmpty() && !day.matches(date)) fail("date", "Data inválida")
        val answers = linkedMapOf<String, String>()
        for (q in SurgeryCatalog.questions) {
            val a = input.answers[q.key]
            if (a.isNullOrEmpty()) continue
            if (a !in SurgeryCatalog.answers && a != UNFILLED) fail("answers", "Resposta inválida em \"${q.label}\"")
            answers[q.key] = a
        }
        for (q in SurgeryCatalog.questions) if (q.whenCondition != null && answers.containsKey(q.whenCondition.key) && !q.applies(answers)) answers[q.key] = "NÃO SE APLICA"
        return input.copy(unit = unit, initials = com.nsp.dashboard.shared.domain.PatientInitials.of(input.initials.orEmpty()).take(12).ifEmpty { null },
            record = input.record.orEmpty().replace(Regex("[^0-9]"), "").take(12).ifEmpty { null },
            admissionDate = input.admissionDate?.ifEmpty { null }, collectionDate = input.collectionDate?.ifEmpty { null }, answers = answers)
    }
}
