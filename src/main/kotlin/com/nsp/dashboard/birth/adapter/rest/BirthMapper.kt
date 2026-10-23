package com.nsp.dashboard.birth.adapter.rest

import com.nsp.dashboard.birth.adapter.rest.request.SaveBirthChecklistRequest
import com.nsp.dashboard.birth.adapter.rest.response.*
import com.nsp.dashboard.birth.domain.*

object BirthMapper {
    fun input(request: SaveBirthChecklistRequest?): BirthInput {
        val r = request ?: SaveBirthChecklistRequest()
        return BirthInput(r.birthDate,r.collectionDate,r.initials,r.record,r.answers,r.details,r.multi,r.bloodLossMl,r.bloodLossIc)
    }
    fun catalog(c: BirthCatalog) = BirthCatalogResponse(c.meta,c.risks,c.categories,c.signatures,c.signatureLabels,
        c.moments.map { m -> BirthMomentResponse(m.id,m.acronym,m.title,m.short,m.questions.map { BirthQuestionResponse(it.key,it.column,it.label,it.kind,it.type,it.options,it.detail,it.detailLabel) }) })
    fun summary(r: BirthChecklist): BirthSummaryResponse {
        val f = BirthRules.fillScore(r); val c = BirthRules.confScore(r)
        return BirthSummaryResponse(r.id,r.competence,r.origin,r.birthDate,r.collectionDate?.ifEmpty { null },r.initials?.ifEmpty { null },r.record?.ifEmpty { null },r.row?.takeUnless { it == 0 },r.displayResponsible,r.userId,
            r.createdAt?.toString() ?: r.submittedAt?.ifEmpty { null },r.updatedAt?.toString(),r.updatedBy,
            BirthCatalog.moments.associate { it.id to BirthRules.fillScore(r,it.id).state },f.pct,f.done,c.pct,c.failures,r.answers["risco_hpp"]?.ifEmpty { null })
    }
    fun detail(r: BirthChecklist): BirthDetailResponse {
        val s = summary(r)
        return BirthDetailResponse(s.id,s.competence,s.origin,s.birthDate,s.collectionDate,s.initials,s.record,s.row,s.responsible,s.userId,
            s.createdAt,s.updatedAt,s.updatedBy,s.moments,s.fill,s.filled,s.compliance,s.failures,s.risk,r.answers,r.details,r.multi,r.bloodLossMl,r.bloodLossIc)
    }
    private fun fill(f: BirthFill) = BirthFillResponse(f.done,f.total,f.pct)
    private fun conf(c: BirthScore) = BirthScoreResponse(c.yes,c.base,c.pct)
    fun stats(s: BirthStatistics) = BirthStatsResponse(BirthFilterResponse(s.filters.from,s.filters.to,s.filters.responsible),s.competences,s.total,s.items,
        fill(s.fill),conf(s.compliance),s.complete,s.completePct,s.blank,s.partial,s.ranges.map { BirthRangeResponse(it.label,it.n) },
        s.byMonth.map { BirthMonthResponse(it.competence,it.total,it.fill,it.compliance,it.complete,it.blank) },
        s.moments.map { BirthMomentStatsResponse(it.moment.id,it.moment.acronym,it.moment.title,fill(it.fill),conf(it.compliance),it.monthlyFill,it.monthlyCompliance) },
        s.questions.map { val q = it.question; BirthQuestionStatsResponse(q.key,q.column,q.label,q.kind,q.type,q.moment,it.filled,it.fill,it.monthlyFill,
            it.yes,it.no,it.yesPct,it.compliance,it.monthlyCompliance,it.options?.map { o -> BirthOptionResponse(o.value,o.n,o.pct) },it.all) },
        s.responsibles.map { BirthResponsibleResponse(it.name,it.n,it.fill,it.compliance) },
        s.worst.map { BirthWorstResponse(it.key,it.label,it.moment,it.pct,it.no,it.base) },
        s.leastFilled.map { BirthLeastFilledResponse(it.key,it.label,it.moment,it.pct,it.missing) },BirthBloodLossResponse(s.bloodLoss.n,s.bloodLoss.mean,s.bloodLoss.max))
}
