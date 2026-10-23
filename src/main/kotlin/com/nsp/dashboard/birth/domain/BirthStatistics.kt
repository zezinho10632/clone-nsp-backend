package com.nsp.dashboard.birth.domain

data class BirthFilter(val from: String? = null, val to: String? = null, val responsible: String? = null) {
    fun matches(r: BirthChecklist) = (from.isNullOrEmpty() || r.competence >= from) &&
        (to.isNullOrEmpty() || r.competence <= to) && (responsible.isNullOrEmpty() || responsible == "all" || r.responsible == responsible)
}
data class BirthRange(val label: String, val n: Int)
data class BirthMonth(val competence: String, val total: Int, val fill: Double?, val compliance: Double?, val complete: Int, val blank: Int)
data class BirthMomentStats(val moment: BirthMoment, val fill: BirthFill, val compliance: BirthScore,
    val monthlyFill: List<Double?>, val monthlyCompliance: List<Double?>)
data class BirthOption(val value: String, val n: Int, val pct: Double?)
data class BirthQuestionStats(val question: BirthQuestion, val filled: Int, val fill: Double?, val monthlyFill: List<Double?>,
    val yes: Int?, val no: Int?, val yesPct: Double?, val compliance: Double?, val monthlyCompliance: List<Double?>?,
    val options: List<BirthOption>?, val all: Int?)
data class BirthResponsible(val name: String, val n: Int, val fill: Double?, val compliance: Double?)
data class BirthWorst(val key: String, val label: String, val moment: String, val pct: Double?, val no: Int, val base: Int)
data class BirthLeastFilled(val key: String, val label: String, val moment: String, val pct: Double?, val missing: Int)
data class BirthBloodLoss(val n: Int, val mean: Long?, val max: Double?)
data class BirthStatistics(val filters: BirthFilter, val competences: List<String>, val total: Int, val items: Int,
    val fill: BirthFill, val compliance: BirthScore, val complete: Int, val completePct: Double?, val blank: Int, val partial: Int,
    val ranges: List<BirthRange>, val byMonth: List<BirthMonth>, val moments: List<BirthMomentStats>, val questions: List<BirthQuestionStats>,
    val responsibles: List<BirthResponsible>, val worst: List<BirthWorst>, val leastFilled: List<BirthLeastFilled>, val bloodLoss: BirthBloodLoss)
object BirthStatisticsCalculator {
    private fun fill(rs: List<BirthChecklist>, mid: String? = null): BirthFill {
        val scores = rs.map { BirthRules.fillScore(it,mid) }; val done = scores.sumOf { it.done }; val total = scores.sumOf { it.total }
        return BirthFill(done,total,BirthRules.pct(done,total))
    }
    private fun conf(rs: List<BirthChecklist>, mid: String? = null): BirthScore {
        val scores = rs.map { BirthRules.confScore(it,mid) }; val yes = scores.sumOf { it.yes }; val base = scores.sumOf { it.base }
        return BirthScore(yes,base,BirthRules.pct(yes,base))
    }
    private fun full(rs: List<BirthChecklist>) = rs.count { BirthRules.fillScore(it).state == "completo" }
    private fun blank(rs: List<BirthChecklist>) = rs.count { BirthRules.fillScore(it).state == "pendente" }
    fun calculate(all: List<BirthChecklist>, filter: BirthFilter = BirthFilter()): BirthStatistics {
        val rs = all.filter(filter::matches); val n = rs.size; val comps = rs.map { it.competence }.distinct().sorted()
        val months = comps.map { c -> rs.filter { it.competence == c } }
        val questions = BirthCatalog.questions.map { q ->
            fun count(sub: List<BirthChecklist>, value: String) = sub.count { it.answers[q.key] == value }
            fun compliance(sub: List<BirthChecklist>): Double? { val yes = count(sub,"SIM"); return BirthRules.pct(yes,yes+count(sub,"NÃO")) }
            val pre = rs.count { BirthRules.filled(it,q) }; val yn = q.type == "yn"
            BirthQuestionStats(q,pre,BirthRules.pct(pre,n),months.map { sub -> BirthRules.pct(sub.count { BirthRules.filled(it,q) },sub.size) },
                if (yn) count(rs,"SIM") else null, if (yn) count(rs,"NÃO") else null, if (yn) compliance(rs) else null,
                if (yn && q.kind == "conf") compliance(rs) else null,
                if (yn && q.kind == "conf") months.map(::compliance) else null,
                q.options?.map { value -> val count = rs.count { if (q.type == "multi") value in it.multi[q.key].orEmpty() else it.answers[q.key] == value }; BirthOption(value,count,BirthRules.pct(count,pre)) },
                if (q.type == "multi") rs.count { it.multi[q.key].orEmpty().size == q.options!!.size } else null)
        }
        val ranges = listOf(Triple(100.0,100.0,"100%"),Triple(90.0,99.9,"90 a 99%"),Triple(70.0,89.9,"70 a 89%"),Triple(1.0,69.9,"1 a 69%"),Triple(0.0,0.0,"Em branco"))
            .map { (a,b,label) -> BirthRange(label,rs.count { BirthRules.fillScore(it).pct!! in a..b }) }
        val loss = rs.mapNotNull { it.bloodLossMl }
        return BirthStatistics(filter,comps,n,BirthCatalog.questions.size,fill(rs),conf(rs),full(rs),BirthRules.pct(full(rs),n),blank(rs),n-full(rs)-blank(rs),ranges,
            months.mapIndexed { i, sub -> BirthMonth(comps[i],sub.size,fill(sub).pct,conf(sub).pct,full(sub),blank(sub)) },
            BirthCatalog.moments.map { m -> BirthMomentStats(m,fill(rs,m.id),conf(rs,m.id),months.map { fill(it,m.id).pct },months.map { conf(it,m.id).pct }) },questions,
            rs.groupBy { it.displayResponsible ?: "Não informado" }.map { (name,sub) -> BirthResponsible(name,sub.size,fill(sub).pct,conf(sub).pct) }.sortedByDescending { it.n },
            questions.filter { it.question.kind == "conf" && (it.yes ?: 0)+(it.no ?: 0) >= 5 }.sortedBy { it.compliance }.take(5)
                .map { BirthWorst(it.question.key,it.question.label,it.question.moment,it.compliance,it.no!!,it.yes!!+it.no!!) },
            questions.sortedBy { it.fill ?: 0.0 }.take(5).map { BirthLeastFilled(it.question.key,it.question.label,it.question.moment,it.fill,n-it.filled) },
            BirthBloodLoss(loss.size,if (loss.isEmpty()) null else Math.round(loss.sum()/loss.size),loss.maxOrNull()))
    }
}
