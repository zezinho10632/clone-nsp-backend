package com.nsp.dashboard.surgery.domain

import java.time.Instant

data class SurgeryFilter(val from: String? = null, val to: String? = null, val sector: String? = null, val unit: String? = null) {
    fun matches(r: SurgeryChecklist) = (from.isNullOrEmpty() || r.competence >= from) && (to.isNullOrEmpty() || r.competence <= to) &&
        (sector.isNullOrEmpty() || sector == "all" || r.sector == sector) && (unit.isNullOrEmpty() || unit == "all" || r.unit == unit)
}
data class SurgeryCount(val yes: Int, val no: Int, val na: Int, val empty: Int, val unfilled: Int, val base: Int, val pct: Double?)
data class SurgeryCompliance(val overall: SurgeryScore, val hh: SurgeryScore, val cc: SurgeryScore)
data class SurgeryMonthStatistics(val competence: String, val total: Int, val hh: Int, val cc: Int, val compliance: Double?)
data class SurgeryPerfect(val n: Int, val pct: Double?, val hh: Double?, val cc: Double?)
data class SurgeryMomentStatistics(val id: String, val acronym: String, val title: String, val overall: SurgeryScore, val hh: SurgeryScore, val cc: SurgeryScore, val monthly: List<Double?>)
data class SurgeryQuestionStatistics(val question: SurgeryQuestion, val overall: SurgeryCount, val hh: SurgeryCount, val cc: SurgeryCount, val monthly: List<Double?>)
data class SurgeryUnitStatistics(val name: String, val n: Int, val compliance: Double?)
data class SurgeryWorst(val key: String, val label: String, val moment: String, val pct: Double?, val no: Int, val base: Int)
data class SurgeryQuality(val invalidDates: Int, val withoutSector: Int, val withoutUnit: Int)
data class SurgeryStatistics(val competences: List<String>, val total: Int, val hh: Int, val cc: Int, val withoutSector: Int,
    val byMonth: List<SurgeryMonthStatistics>, val compliance: SurgeryCompliance, val complete: Int, val inProgress: Int,
    val perfect: SurgeryPerfect, val moments: List<SurgeryMomentStatistics>, val questions: List<SurgeryQuestionStatistics>,
    val units: List<SurgeryUnitStatistics>, val worst: List<SurgeryWorst>, val quality: SurgeryQuality, val last: Instant?)
object SurgeryStatisticsCalculator {
    private fun pooled(rs: List<SurgeryChecklist>, moment: String? = null): SurgeryScore {
        val scores = rs.map { SurgeryRules.recordScore(it, moment) }
        val yes = scores.sumOf { it.yes }; val base = scores.sumOf { it.base }
        return SurgeryScore(yes, base, SurgeryRules.pct(yes, base))
    }
    private fun count(rs: List<SurgeryChecklist>, q: SurgeryQuestion): SurgeryCount {
        // Cada checklist conta pela regra da sua competência (a nova vale a partir de 2026-11 e só nas perguntas de conformidade).
        val kinds = rs.filter { q.applies(it.answers) }.map { SurgeryRules.kindOf(it.competence, it.answers[q.key], q.kind == "conf") }
        fun of(kind: SurgeryAnswerKind) = kinds.count { it == kind }
        val yes = of(SurgeryAnswerKind.YES); val no = of(SurgeryAnswerKind.NO); val unfilled = of(SurgeryAnswerKind.UNFILLED)
        val base = yes + no + unfilled
        return SurgeryCount(yes, no, of(SurgeryAnswerKind.NOT_APPLICABLE), of(SurgeryAnswerKind.BLANK), unfilled, base, SurgeryRules.pct(yes, base))
    }
    private fun jsTruthy(value: Any?): Boolean = when (value) {
        null -> false
        is Boolean -> value
        is String -> value.isNotEmpty()
        is Number -> value.toDouble() != 0.0 && !value.toDouble().isNaN()
        else -> true // Empty arrays and objects are truthy in the prototype too.
    }
    fun calculate(all: List<SurgeryChecklist>, filter: SurgeryFilter = SurgeryFilter()): SurgeryStatistics {
        val rs = all.filter(filter::matches)
        val comps = rs.map { it.competence }.distinct().sorted()
        val hh = rs.filter { it.sector == "HH" }; val cc = rs.filter { it.sector == "CC" }
        val questions = SurgeryCatalog.questions.map { q -> SurgeryQuestionStatistics(q, count(rs,q), count(hh,q), count(cc,q), comps.map { c -> count(rs.filter { it.competence == c },q).pct }) }
        val moments = SurgeryCatalog.moments.map { m -> SurgeryMomentStatistics(m.id,m.acronym,m.title,pooled(rs,m.id),pooled(hh,m.id),pooled(cc,m.id),comps.map { c -> pooled(rs.filter { it.competence == c },m.id).pct }) }
        val complete = rs.filter(SurgeryRules::isComplete)
        val perfect = complete.filter { SurgeryRules.recordScore(it).failures == 0 }
        return SurgeryStatistics(comps,rs.size,hh.size,cc.size,rs.size-hh.size-cc.size,
            comps.map { c -> val monthly = rs.filter { it.competence == c }; SurgeryMonthStatistics(c,monthly.size,monthly.count { it.sector == "HH" },monthly.count { it.sector == "CC" },pooled(monthly).pct) },
            SurgeryCompliance(pooled(rs),pooled(hh),pooled(cc)),complete.size,rs.size-complete.size,
            SurgeryPerfect(perfect.size,SurgeryRules.pct(perfect.size,complete.size),SurgeryRules.pct(perfect.count { it.sector == "HH" },complete.count { it.sector == "HH" }),SurgeryRules.pct(perfect.count { it.sector == "CC" },complete.count { it.sector == "CC" })),
            moments,questions,
            rs.groupBy { it.unit?.ifEmpty { null } ?: "Não informada" }.map { (name, rows) -> SurgeryUnitStatistics(name,rows.size,pooled(rows).pct) }.sortedByDescending { it.n },
            questions.filter { it.question.kind == "conf" && it.overall.base >= 5 }.sortedBy { it.overall.pct }.take(5).map { SurgeryWorst(it.question.key,it.question.label,it.question.moment,it.overall.pct,it.overall.no,it.overall.base) },
            SurgeryQuality(rs.count { jsTruthy(it.invalidDates) },rs.count { it.sector.isNullOrEmpty() },rs.count { it.unit.isNullOrEmpty() }),
            rs.mapNotNull { it.updatedAt ?: it.createdAt }.maxOrNull())
    }
}
