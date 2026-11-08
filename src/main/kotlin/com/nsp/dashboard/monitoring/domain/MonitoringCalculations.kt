package com.nsp.dashboard.monitoring.domain

import java.util.UUID
import kotlin.math.floor

object MonitoringCalculations {
    const val qualityTarget = 80.0
    const val admissionTarget = 95.0
    fun qualityStatus(percent: Double?, target: Double = qualityTarget): String? = when {
        percent == null -> null
        percent >= target -> "ok"
        percent >= target - 10 -> "perto"
        else -> "longe"
    }
    fun rounded(value: Double) = floor(value * 10 + 0.5) / 10
    fun percentage(numerator: Int, denominator: Int): Double? = if (denominator == 0) null else rounded(numerator * 100.0 / denominator)

    /** `choices` (meta → chave da pergunta) troca, no indicador do Dashboard, o % da meta inteira pelo % da pergunta escolhida; os `metas` não mudam. */
    fun calculate(entries: List<MonitoringEntryData>, fields: MonitoringFields, choices: Map<String, String> = emptyMap(), profiles: Map<UUID, String> = emptyMap()): MonitoringCalculation {
        val patients = entries.filter { it.kind == "patient" }
        // `profiles` (setor → perfil) diz qual configuração vale para cada unidade; setor fora do mapa usa o padrão. Com unidades dos dois
        // perfis (Painel do hospital), as perguntas dos dois aparecem e cada lançamento conta pela configuração da sua unidade.
        fun profileOf(entry: MonitoringEntryData) = profiles[entry.sectorId] ?: MonitoringProfiles.standard
        val shown = (profiles.values + patients.map(::profileOf)).toSet().ifEmpty { setOf(MonitoringProfiles.standard) }
        val views = MonitoringProfiles.all.filter { it in shown }.associateWith { fields.forProfile(it) }
        fun count(meta: String, questions: List<MonitoringQuestion>, only: (MonitoringEntryData) -> Boolean = { true }) = questions.distinctBy { it.key }.map { q ->
            val responses = patients.filter { entry ->
                val view = views.getValue(profileOf(entry)).metas[meta].orEmpty()
                only(entry) && entry.notApplicable[meta] != true && view.find { it.key == q.key }?.visible(entry.answers[meta].orEmpty(), view) == true
            }.mapNotNull { it.answers[meta]?.get(q.key)?.takeIf(String::isNotBlank) }
            MonitoringQuestionResult(q.key, q.text, q.type, q.percentage, q.group, responses.count { it == "SIM" }, responses.count { it == "NÃO" }, responses.count { it == "NÃO SE APLICA" })
        }
        val metas = MonitoringMetas.patient.associateWith { meta ->
            val questions = count(meta, views.values.flatMap { it.metas.getValue(meta).filter { q -> q.active } })
            val percentages = questions.filter { it.percentage && it.valid > 0 }.map { it.yes * 100.0 / it.valid }
            MonitoringMetaResult(if (percentages.isEmpty()) null else rounded(percentages.average()), questions)
        }
        // Meta 7.1 (só neonatal): contagem por pergunta, sem % geral e fora de todo o resto (Dashboard, aprovação, Boletim, progresso).
        val care = views[MonitoringProfiles.neonatal]?.metas?.get(MonitoringMetas.careMeta)?.filter { it.active }?.takeIf { it.isNotEmpty() }?.let { questions ->
            MonitoringMetaResult(null, count(MonitoringMetas.careMeta, questions) { profileOf(it) == MonitoringProfiles.neonatal })
        }
        val hygiene = entries.filter { it.kind == "hygiene" }
        fun opportunities(values: List<String>) = MonitoringOpportunityResult(values.size, values.count { it != "NÃO HIGIENIZOU" })
        val hygieneResult = MonitoringHygieneResult(
            opportunities(hygiene.flatMap { it.moments.values }),
            MonitoringMetas.professionals.associateWith { category -> opportunities(hygiene.filter { it.professional == category }.flatMap { it.moments.values }) },
            MonitoringMetas.moments.associateWith { moment -> opportunities(hygiene.mapNotNull { it.moments[moment] }) },
            percentage(hygiene.count { it.technique == "TÉCNICA CORRETA" }, hygiene.count { it.technique in MonitoringMetas.techniques.take(2) }),
            hygiene.count { it.adornment == "SIM" },
            percentage(hygiene.count { it.adornment == "SIM" }, hygiene.count { it.adornment != null }),
        )
        fun risk(meta: String, key: String, levels: List<String>): MonitoringRiskResult {
            val responses = patients.filter { it.notApplicable[meta] != true }.mapNotNull { it.answers[meta]?.get(key)?.takeIf(String::isNotBlank) }
            val assessed = responses.count { it != "NÃO AVALIADO" }
            return MonitoringRiskResult(responses.size, assessed, percentage(assessed, responses.size), levels.associateWith { percentage(responses.count { r -> r == it }, assessed) },
                levels.associateWith { responses.count { r -> r == it } })
        }
        val fall = risk("06", "escala_adm", listOf("BAIXO", "MÉDIO", "ALTO"))
        val pressure = risk("07", "risco_adm", listOf("SEM RISCO", "BAIXO", "MODERADO", "ALTO", "MUITO ALTO"))
        // Escolha sem respostas válidas (ou de pergunta que saiu do %) volta ao % da meta, para o indicador não sumir do Dashboard.
        fun indicator(meta: String) = choices[meta]?.let { key -> metas.getValue(meta).questions.find { it.key == key && it.percentage && it.valid > 0 }?.percent } ?: metas.getValue(meta).percent
        fun question(meta: String, key: String) = metas.getValue(meta).questions.find { it.key == key }?.percent
        // Metas 06 e 07: a escolha troca o valor "da meta" (a pergunta diária). O campo de admissão do Dashboard segue como está.
        // Sem escolha, ou escolha sem resposta válida, fica a diária. Escolha antiga gravada com escala_adm/risco_adm (já não vale) é ignorada.
        fun riskIndicator(meta: String) = choices[meta]?.takeIf { it != MonitoringMetas.admissionQuestion[meta] }?.let { key ->
            metas.getValue(meta).questions.find { it.key == key && it.percentage && it.valid > 0 }?.percent
        } ?: question(meta, MonitoringMetas.dailyQuestion)
        // Meta 05: a única opção é o % geral de adesão, que já é o que vai ao Dashboard; a escolha só deixa isso marcado.
        val result = MonitoringIndicatorResult(
            linkedMapOf("completeWristband" to indicator("01"), "patientCommunication" to indicator("02"),
                "medicationIdentified" to indicator("03"), "handHygieneAdherence" to hygieneResult.total.percent,
                "fallRiskAssessmentAdmission" to fall.assessedOnAdmission, "fallRiskAssessment" to riskIndicator("06"),
                "pressureInjuryRiskAssessmentAdmission" to pressure.assessedOnAdmission, "pressureInjuryRiskAssessment" to riskIndicator("07")),
            mapOf("assessedOnAdmission" to fall.assessedOnAdmission, "highRisk" to fall.levels["ALTO"], "mediumRisk" to fall.levels["MÉDIO"], "lowRisk" to fall.levels["BAIXO"]),
            mapOf("assessedOnAdmission" to pressure.assessedOnAdmission, "veryHigh" to pressure.levels["MUITO ALTO"], "highRisk" to pressure.levels["ALTO"], "moderateRisk" to pressure.levels["MODERADO"], "lowRisk" to pressure.levels["BAIXO"], "notAssessed" to pressure.levels["SEM RISCO"], "mediumRisk" to null),
        )
        return MonitoringCalculation(MonitoringMetas.all.associateWith { if (it == "05") MonitoringMetaResult(hygieneResult.total.percent, emptyList()) else metas.getValue(it) }, hygieneResult, fall, pressure, result, care)
    }
    fun progress(entries: List<MonitoringEntryData>, fields: MonitoringFields, quotas: Map<String, Int>, sectorName: String, competence: String): MonitoringProgress {
        // Perfil da unidade aplicado aqui, para todos os chamadores (envio, painel, exportação); a Meta 7.1 não está em `all`.
        val profile = fields.forSector(sectorName, competence)
        val metas = MonitoringMetas.all.associateWith { meta ->
            MonitoringMetaProgress(entries.count { if (meta == "05") it.hygieneDone(sectorName) else it.metaDone(meta, profile) }, quotas.getValue(meta))
        }
        return MonitoringProgress(metas, metas.values.sumOf { minOf(it.done, it.quota) }, metas.values.sumOf { it.quota })
    }
}
data class MonitoringQuestionResult(val key: String, val text: String, val type: String, val percentage: Boolean, val group: String?, val yes: Int, val no: Int, val notApplicable: Int) {
    val valid get() = yes + no
    val percent get() = MonitoringCalculations.percentage(yes, valid)
}
data class MonitoringMetaResult(val percent: Double?, val questions: List<MonitoringQuestionResult>)
data class MonitoringOpportunityResult(val observed: Int, val cleaned: Int) { val percent get() = MonitoringCalculations.percentage(cleaned, observed) }
data class MonitoringHygieneResult(val total: MonitoringOpportunityResult, val byProfessional: Map<String, MonitoringOpportunityResult>, val byMoment: Map<String, MonitoringOpportunityResult>, val correctTechnique: Double?, val adornmentCount: Int, val adornmentPercent: Double?)
data class MonitoringRiskResult(val responses: Int, val assessed: Int, val assessedOnAdmission: Double?, val levels: Map<String, Double?>, val levelCounts: Map<String, Int>)
data class MonitoringIndicatorResult(val complianceIndicator: Map<String, Double?>, val fallRisk: Map<String, Double?>, val pressureInjuryRisk: Map<String, Double?>)
data class MonitoringCalculation(val metas: Map<String, MonitoringMetaResult>, val hygiene: MonitoringHygieneResult, val fallRisk: MonitoringRiskResult, val pressureInjuryRisk: MonitoringRiskResult, val result: MonitoringIndicatorResult,
    /** Meta 7.1 (cuidados específicos, só neonatal): só contagens por pergunta; nada daqui vai ao Dashboard. */
    val specificCare: MonitoringMetaResult? = null)
data class MonitoringMetaProgress(val done: Int, val quota: Int)
data class MonitoringProgress(val metas: Map<String, MonitoringMetaProgress>, val done: Int, val quota: Int)
