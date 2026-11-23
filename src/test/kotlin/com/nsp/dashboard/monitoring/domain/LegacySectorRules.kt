package com.nsp.dashboard.monitoring.domain

/**
 * Apoio de teste: as regras que a V35 grava para as unidades que já existiam, lidas pelo nome como o código fazia até 22/11/2026.
 * Os testes de cálculo continuam escritos com o nome da unidade; quem resolve a regra em produção é [MonitoringSectorRules].
 */
private val neonatalSectors = setOf("UTINEONATAL", "UCINCO", "UCINCA")
private val neonatalFrom = mapOf("3A" to "2026-10", "3B" to "2026-11")

fun MonitoringProfiles.of(sectorName: String, competence: String): String {
    val key = key(sectorName)
    return if (key in neonatalSectors || (neonatalFrom[key]?.let { competence >= it } == true)) neonatal else standard
}
fun legacyUnitRules(sectorName: String, competence: String) =
    MonitoringUnitRules(MonitoringProfiles.of(sectorName, competence), MonitoringSectors.isIntensiveCare(sectorName))
fun MonitoringFields.forSector(sectorName: String, competence: String) = forProfile(MonitoringProfiles.of(sectorName, competence))
fun MonitoringEntryData.hygieneDone(sectorName: String) = hygieneDone(MonitoringSectors.isIntensiveCare(sectorName))
fun MonitoringCalculations.progress(entries: List<MonitoringEntryData>, fields: MonitoringFields, quotas: Map<String, Int>, sectorName: String, competence: String) =
    progress(entries, fields, quotas, legacyUnitRules(sectorName, competence))
/** Leitura da planilha com o perfil decidido pelo nome cadastrado da unidade. */
fun legacyProfileOf(sectorName: (String) -> String? = { it }): (String, String) -> String =
    { unit, competence -> MonitoringProfiles.of(sectorName(unit).orEmpty(), competence) }
/** As linhas que a V35 gravaria para estas unidades (id e nome cadastrado). */
fun legacySectorRules(vararg sectors: Pair<java.util.UUID, String>): MonitoringSectorRules {
    val at = java.time.Instant.parse("2026-11-22T00:00:00Z")
    return MonitoringSectorRules(sectors.flatMap { (id, name) ->
        val key = MonitoringProfiles.key(name)
        listOfNotNull(
            MonitoringSectorRule(id, MonitoringSectorRuleKind.UNIT_TYPE, if (MonitoringSectors.isIntensiveCare(name)) MonitoringUnitTypes.intensiveCare else MonitoringUnitTypes.ward, null, null, "Sistema", at),
            if (key in neonatalSectors) MonitoringSectorRule(id, MonitoringSectorRuleKind.QUESTION_PROFILE, MonitoringProfiles.neonatal, null, null, "Sistema", at) else null,
            neonatalFrom[key]?.let { MonitoringSectorRule(id, MonitoringSectorRuleKind.QUESTION_PROFILE, MonitoringProfiles.neonatal, it, null, "Sistema", at) },
        )
    })
}
