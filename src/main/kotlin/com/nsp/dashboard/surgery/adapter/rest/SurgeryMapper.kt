package com.nsp.dashboard.surgery.adapter.rest

import com.nsp.dashboard.surgery.adapter.rest.request.SaveSurgeryChecklistRequest
import com.nsp.dashboard.surgery.adapter.rest.response.*
import com.nsp.dashboard.surgery.domain.*

object SurgeryMapper {
    fun input(r: SaveSurgeryChecklistRequest) = SurgeryInput(r.sector,r.unit,r.procedureDate,r.admissionDate,r.collectionDate,r.initials,r.record,r.answers)
    private fun condition(c: SurgeryCondition?) = c?.let { SurgeryConditionResponse(it.key,it.value) }
    fun catalog(c: SurgeryCatalog) = SurgeryCatalogResponse(c.meta,c.sectors.map { SurgerySectorResponse(it.key,it.value) },c.units,c.answers,
        c.moments.map { m -> SurgeryMomentResponse(m.id,m.acronym,m.title,m.short,m.questions.map { SurgeryQuestionResponse(it.key,it.column,it.label,it.kind,condition(it.whenCondition)) }) })
    fun summary(r: SurgeryChecklist): ChecklistSummaryResponse {
        val s = r.score
        return ChecklistSummaryResponse(r.id,r.competence,r.origin,r.sector,r.unit,r.procedureDate,r.admissionDate,r.collectionDate,r.initials,r.record,
            r.userId,r.displayUserName,r.createdAt,r.updatedAt,r.updatedBy,r.invalidDates,r.sheet,r.row,
            r.momentStates,r.complete,s.pct,s.failures)
    }
    fun detail(r: SurgeryChecklist): ChecklistDetailResponse {
        val s = summary(r)
        return ChecklistDetailResponse(s.id,s.competence,s.origin,s.sector,s.unit,s.procedureDate,s.admissionDate,s.collectionDate,s.initials,s.record,
            s.userId,s.userName,s.createdAt,s.updatedAt,s.updatedBy,s.invalidDates,s.sheet,s.row,s.moments,s.complete,s.compliance,s.failures,r.answers)
    }
    private fun score(s: SurgeryScore) = SurgeryScoreResponse(s.yes,s.base,s.pct)
    private fun count(s: SurgeryCount) = SurgeryCountResponse(s.yes,s.no,s.na,s.empty,s.unfilled,s.base,s.pct)
    fun stats(s: SurgeryStatistics) = SurgeryStatsResponse(s.competences,s.total,s.hh,s.cc,s.withoutSector,
        s.byMonth.map { SurgeryMonthResponse(it.competence,it.total,it.hh,it.cc,it.compliance) },
        SurgeryComplianceResponse(score(s.compliance.overall),score(s.compliance.hh),score(s.compliance.cc)),s.complete,s.inProgress,
        SurgeryPerfectResponse(s.perfect.n,s.perfect.pct,s.perfect.hh,s.perfect.cc),
        s.moments.map { SurgeryMomentStatsResponse(it.id,it.acronym,it.title,score(it.overall),score(it.hh),score(it.cc),it.monthly) },
        s.questions.map { val q = it.question; SurgeryQuestionStatsResponse(q.key,q.column,q.label,q.kind,q.moment,condition(q.whenCondition),count(it.overall),count(it.hh),count(it.cc),it.monthly) },
        s.units.map { SurgeryUnitResponse(it.name,it.n,it.compliance) },s.worst.map { SurgeryWorstResponse(it.key,it.label,it.moment,it.pct,it.no,it.base) },
        SurgeryQualityResponse(s.quality.invalidDates,s.quality.withoutSector,s.quality.withoutUnit),s.last)
}
