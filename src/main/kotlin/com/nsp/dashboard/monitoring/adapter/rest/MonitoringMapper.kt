package com.nsp.dashboard.monitoring.adapter.rest

import com.nsp.dashboard.monitoring.domain.*
import com.nsp.dashboard.monitoring.usecase.command.*
import com.nsp.dashboard.monitoring.usecase.query.*
import com.nsp.dashboard.monitoring.adapter.rest.request.*
import com.nsp.dashboard.monitoring.adapter.rest.response.*
import java.util.UUID

object MonitoringMapper {
    fun input(id: UUID, r: SaveMonitoringEntryRequest) = SaveMonitoringEntryInput(id, MonitoringEntryData(r.kind, r.competence, r.sectorId, r.name, r.record, r.bed, r.admissionDate, r.monitoringDate, r.answers, r.notApplicable, r.professional, r.shift, r.adornment, r.moments, r.technique), r.reason, r.baseUpdatedAt, r.offline == true, if (r.offline == true) r.deviceAt else null)
    fun input(r: SaveMonitoringDistributionRequest) = SaveMonitoringDistributionInput(r.competence, r.sectorId, r.collaboratorId, r.quotas ?: MonitoringMetas.defaultQuotas, r.extra, r.replaceExisting, r.hygieneResponsible)
    fun question(r: MonitoringQuestionRequest) = MonitoringQuestion(r.key, r.text, r.type, r.percentage, r.options, r.active, r.optional, r.group, r.`when`, r.locked)
    fun user(u: MonitoringUser) = MonitoringUserResponse(u.id, u.name, u.email)
    fun sent(s: MonitoringSent) = MonitoringSentResponse(s.at, s.by, s.byName, s.done, s.quota)
    fun approval(a: MonitoringApproval) = MonitoringApprovalResponse(a.at, a.by, a.byName)
    fun progress(p: MonitoringProgress) = MonitoringProgressResponse(p.metas.mapValues { MonitoringMetaProgressResponse(it.value.done, it.value.quota) }, p.done, p.quota)
    fun distribution(d: MonitoringDistribution) = MonitoringDistributionResponse(d.competence, d.sectorId, user(d.responsible), d.quotas, d.extra, d.sent?.let(::sent), d.approved?.let(::approval), d.hygieneResponsible?.let(::user))
    fun unit(u: MonitoringUnitView) = MonitoringUnitResponse(MonitoringSectorResponse(u.sector.id, u.sector.name), u.distribution.competence, u.distribution.quotas, user(u.distribution.responsible), u.distribution.sent?.let(::sent), u.distribution.approved?.let(::approval), u.closed, progress(u.progress), u.changes, result(u.calculation.result), choices(u.choices), u.rules.profile, u.rules.intensiveCare, u.distribution.hygieneResponsible?.let(::user), u.hygieneOnly)
    fun choices(c: Map<String, MonitoringIndicatorChoice>) = c.mapValues { MonitoringIndicatorChoiceResponse(it.value.questionKey, it.value.by, it.value.byName, it.value.at) }
    fun choice(r: ChooseMonitoringIndicatorResult) = MonitoringIndicatorChoiceResultResponse(choices(r.choices), result(r.result))
    fun offlineUsage(u: MonitoringOfflineUsage) = MonitoringOfflineUsageResponse(u.competence, u.total, u.offline, u.units.map { unit ->
        MonitoringOfflineUsageUnitResponse(unit.sectorId, unit.sectorName, unit.total, unit.offline, unit.people.map { MonitoringOfflineUsagePersonResponse(it.userId, it.userName, it.total, it.offline) })
    })
    fun entry(e: MonitoringEntry): MonitoringEntryResponse {
        val d = e.data
        return MonitoringEntryResponse(e.id, d.kind, d.competence, d.sectorId, d.name, d.record, d.bed, d.admissionDate, d.monitoringDate, d.answers, d.notApplicable, d.professional, d.shift, d.adornment, d.moments, d.technique, user(e.createdBy), e.createdAt, user(e.updatedBy), e.updatedAt, e.deleted, e.fieldsVersion)
    }
    fun fix(f: MonitoringFix) = MonitoringFixResponse(f.id, f.entryId, f.sectorId, f.sector, f.competence, f.patient, f.field, f.question, f.before, f.after, f.reason, f.afterSend, f.userId, f.userName, f.userEmail, f.at)
    fun entries(e: MonitoringUnitEntries): MonitoringEntriesResponse {
        val u = unit(e.unit)
        return MonitoringEntriesResponse(u.sector, u.quotas, u.sent, u.approved, u.closed, u.responsible, e.users, e.entries.map(::entry), e.fixes.map(::fix), u.progress, u.profile, u.intensiveCare, u.hygieneResponsible, u.hygieneOnly)
    }
    private fun questions(metas: Map<String, List<MonitoringQuestion>>) = metas.mapValues { (_, questions) -> questions.map { MonitoringQuestionResponse(it.key, it.text, it.type, it.percentage, it.options, it.active, it.optional, it.group, it.`when`, it.locked) } }
    fun fields(f: MonitoringFields, changes: List<String> = emptyList()) = MonitoringFieldsResponse(f.version, questions(f.metas), f.updatedBy?.let(::user), f.updatedAt, changes, questions(f.profileMetas(MonitoringProfiles.neonatal)))
    fun result(r: MonitoringIndicatorResult): MonitoringResultResponse {
        val c = r.complianceIndicator; val f = r.fallRisk; val p = r.pressureInjuryRisk
        return MonitoringResultResponse(
            MonitoringComplianceResponse(c["completeWristband"], c["patientCommunication"], c["medicationIdentified"], c["handHygieneAdherence"], c["fallRiskAssessmentAdmission"], c["fallRiskAssessment"], c["pressureInjuryRiskAssessmentAdmission"], c["pressureInjuryRiskAssessment"]),
            MonitoringFallRiskResponse(f["assessedOnAdmission"], f["highRisk"], f["mediumRisk"], f["lowRisk"]),
            MonitoringPressureInjuryRiskResponse(p["assessedOnAdmission"], p["veryHigh"], p["highRisk"], p["moderateRisk"], p["lowRisk"], p["notAssessed"], p["mediumRisk"]),
        )
    }
    fun opportunity(r: MonitoringOpportunityResult) = MonitoringOpportunityResponse(r.observed, r.cleaned, r.percent)
    fun risk(r: MonitoringRiskResult) = MonitoringRiskResponse(r.responses, r.assessed, r.assessedOnAdmission, r.levels, r.levelCounts)
    fun record(r: MonitoringRecordView): MonitoringRecordResponse {
        val e = r.entry; val d = e.data
        return MonitoringRecordResponse(e.id, d.kind, MonitoringSectorResponse(r.unit.sector.id, r.unit.sector.name), user(r.unit.distribution.responsible), d.name, d.record, d.bed, d.admissionDate, d.monitoringDate, d.professional, d.shift, r.metas, r.done, user(e.createdBy), e.createdAt, user(e.updatedBy), e.updatedAt, r.fixes > 0, r.fixes)
    }
    fun panel(p: MonitoringPanel): MonitoringPanelResponse {
        val c = p.calculation; val h = c.hygiene
        fun metaResult(meta: MonitoringMetaResult) = MonitoringMetaResultResponse(meta.percent, meta.questions.map { MonitoringQuestionResultResponse(it.key, it.text, it.type, it.percentage, it.group, it.yes, it.no, it.notApplicable, it.valid, it.percent) })
        val metas = c.metas.mapValues { (_, meta) -> metaResult(meta) }
        return MonitoringPanelResponse(metas, result(c.result), MonitoringHygieneResponse(opportunity(h.total), h.byProfessional.mapValues { opportunity(it.value) }, h.byMoment.mapValues { opportunity(it.value) }, h.correctTechnique, h.adornmentCount, h.adornmentPercent), risk(c.fallRisk), risk(c.pressureInjuryRisk), p.snapshot.units.map(::unit), p.records.map(::record), p.snapshot.fixes.map(::fix), c.specificCare?.let(::metaResult))
    }
    fun send(r: SendMonitoringUnitResult) = MonitoringSendResponse(sent(r.sent), progress(r.progress), result(r.result))
    fun approve(r: ApproveMonitoringUnitResult) = MonitoringApproveResponse(approval(r.approved), result(r.result))
    fun sectorRule(row: MonitoringSectorRuleRow) = MonitoringSectorRuleRowResponse(MonitoringSectorResponse(row.sector.id, row.sector.name), row.states.entries.associate { (kind, state) ->
        val value = when (kind) {
            MonitoringSectorRuleKind.UNIT_TYPE -> if (row.rules.intensiveCare) MonitoringUnitTypes.intensiveCare else MonitoringUnitTypes.ward
            MonitoringSectorRuleKind.QUESTION_PROFILE -> row.rules.profile
        }
        kind.name to MonitoringSectorRuleStateResponse(value, state.inForce?.validFrom, state.inForce != null,
            state.history.map { MonitoringSectorRuleEntryResponse(it.value, it.validFrom, it.byName, it.at) })
    })
    fun sectorRuleChange(c: MonitoringSectorRuleChange) = MonitoringSectorRuleChangeResponse(c.affected.map { MonitoringSectorRuleAffectedMonthResponse(it.competence, it.entries, it.sent, it.approved) }, c.blocked)
    fun sectorRuleInput(sectorId: UUID, rule: String, r: SetMonitoringSectorRuleRequest) = SetMonitoringSectorRuleInput(sectorId,
        MonitoringSectorRuleKind.entries.find { it.name == rule } ?: throw com.nsp.dashboard.shared.domain.ValidationException("rule", "Regra inválida"), r.value, r.validFrom)
}
