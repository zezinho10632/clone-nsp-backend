package com.nsp.dashboard.monitoring.domain

import com.nsp.dashboard.monitoring.MonitoringFixtures as F
import com.nsp.dashboard.shared.domain.ValidationException
import org.junit.jupiter.api.Test
import java.util.UUID
import kotlin.test.*

/** Perfil neonatal (pedido de 07/11/2026): unidade neonatal × padrão, Meta 7.1 fora do Dashboard/progresso, % da Meta 02, planilha. Dados fictícios. */
class MonitoringNeonatalProfileTest {
    private val fields = F.fieldsWithNeonatal()
    private val neonatalSector = UUID.randomUUID()
    private val standardSector = F.sectorId
    private val profiles = mapOf(neonatalSector to MonitoringProfiles.neonatal)
    private val standardProfiles = mapOf(standardSector to MonitoringProfiles.standard)
    private val mixed = profiles + standardProfiles
    private fun neonatal(answers: Map<String, Map<String, String>>, notApplicable: Map<String, Boolean> = emptyMap()) =
        MonitoringEntryData("patient", "2026-10", neonatalSector, "Paciente Fictício Beta", "FIC-71071", answers = answers, notApplicable = notApplicable)

    @Test fun `regra de perfil por nome do setor ignora acento, caixa e espacos`() {
        listOf("UTI NEONATAL", "uti neonatal", " UTI  Neonatal ", "UTINEONATAL", "UCINCO", "ucinco", "UCINCA", "Ucinca ", "UTI NEONATÁL").forEach {
            // UTI NEONATAL, UCINCO e UCINCA: neonatal em qualquer competência.
            listOf("2026-10", "2026-11", "2025-01").forEach { month -> assertEquals(MonitoringProfiles.neonatal, MonitoringProfiles.of(it, month), "$it $month") }
        }
        listOf("UTI PEDIÁTRICA", "UTI GERAL 1", "UTI", "NEONATAL", "UCINCO 2", "2A - GASTRO", "").forEach {
            listOf("2026-10", "2026-11", "2027-01").forEach { month -> assertEquals(MonitoringProfiles.standard, MonitoringProfiles.of(it, month), "$it $month") }
        }
    }

    @Test fun `3A neonatal desde outubro e 3B desde novembro de 2026`() {
        listOf("3A", "3B", "3a", " 3 B ", "3Á").forEach {
            listOf("2026-09", "2026-01", "2025-12").forEach { month -> assertEquals(MonitoringProfiles.standard, MonitoringProfiles.of(it, month), "$it $month") }
            listOf("2026-11", "2026-12", "2027-01").forEach { month -> assertEquals(MonitoringProfiles.neonatal, MonitoringProfiles.of(it, month), "$it $month") }
        }
        // Douglas, 09/11/2026: substitui outubro padrão só para a 3A; a 3B continua igual.
        listOf("3A", "3a", " 3 A ", "3Á").forEach { assertEquals(MonitoringProfiles.neonatal, MonitoringProfiles.of(it, "2026-10"), it) }
        listOf("3B", " 3 B ").forEach { assertEquals(MonitoringProfiles.standard, MonitoringProfiles.of(it, "2026-10"), it) }
        listOf("3C", "3A - ALA", "13A").forEach { assertEquals(MonitoringProfiles.standard, MonitoringProfiles.of(it, "2026-11"), it) }
    }

    @Test fun `tabela de competencias igual ao frontend`() {
        listOf(
            Triple("3A", "2026-09", "standard"), Triple("3A", "2026-10", "neonatal"),
            Triple("3B", "2026-10", "standard"), Triple("3B", "2026-11", "neonatal"),
            Triple("UCINCO", "2026-10", "neonatal"), Triple("UTI GERAL 1", "2026-10", "standard"),
        ).forEach { (name, month, profile) -> assertEquals(profile, MonitoringProfiles.of(name, month), "$name $month") }
    }

    @Test fun `visao e progresso da 3A seguem a competencia`() {
        // Douglas, 09/11/2026: a fronteira da 3A passa de novembro para outubro.
        val september = fields.forSector("3A", "2026-09")
        assertEquals(fields.metas, september.metas)
        assertFalse("71" in september.metas)
        assertEquals(listOf("apresentam", "boletim", "bioimagem", "mudanca"), september.metas.getValue("02").map { it.key })
        assertEquals("Escala de MEWS na admissão", september.metas.getValue("06").single { it.key == "mews_adm" }.text)
        val october = fields.forSector("3A", "2026-10")
        assertEquals(fields.neonatal, october.metas)
        assertEquals(october.metas, fields.forSector("3A", "2026-11").metas)
        assertTrue("71" in october.metas)
        assertEquals("Escala de PEWS na admissão", october.metas.getValue("06").single { it.key == "mews_adm" }.text)
        assertEquals(fields.metas, fields.forSector("UTI GERAL 1", "2026-11").metas)
        assertEquals(fields.neonatal, fields.forSector("UCINCO", "2026-10").metas)
        // O progresso usa a visão da competência.
        val quotas = MonitoringMetas.defaultQuotas
        assertEquals(MonitoringCalculations.progress(listOf(neonatal(emptyMap())), fields, quotas, "UCINCO", "2026-10"),
            MonitoringCalculations.progress(listOf(neonatal(emptyMap())), fields, quotas, "3A", "2026-11"))
    }

    @Test fun `perfil neonatal tem a Meta 02 com 8 perguntas yn no percentual, PEWS e a Meta 7_1`() {
        val view = fields.forSector("UTI NEONATAL", "2026-10")
        val active02 = view.metas.getValue("02").filter { it.active }
        assertEquals(listOf("apresentam", "testes", "amamentacao_ordenha", "vacinas", "licencas_beneficios", "cuidados_seguros_rn", "uso_sog_sng", "preparo_alta"), active02.map { it.key })
        assertTrue(active02.all { it.type == "yn" && it.percentage })
        assertEquals("Profissionais apresentam-se ao paciente / acompanhante?", active02.first().text)
        assertEquals("*Testes (olhinho, coraçãozinho, linguinha, pezinho, orelhinha)", active02[1].text)
        // As perguntas antigas continuam, desativadas (nunca se apaga).
        assertEquals(listOf("boletim", "bioimagem", "mudanca"), view.metas.getValue("02").filterNot { it.active }.map { it.key })
        assertEquals("Escala de PEWS na admissão", view.metas.getValue("06").single { it.key == "mews_adm" }.text)
        assertEquals("Escala de PEWS diária", view.metas.getValue("06").single { it.key == "mews_dia" }.text)
        assertEquals(fields.metas.getValue("06").map { it.copy(text = "") }, view.metas.getValue("06").map { it.copy(text = "") })
        assertEquals(listOf("lesao_mamas", "mamas_turgidas", "edemas", "fototerapia", "ferida_operatoria", "orientacao_amamentacao"), view.metas.getValue("71").map { it.key })
        assertTrue(view.metas.getValue("71").all { it.type == "yn" && it.active })
        // Metas 01, 03 e 07 iguais ao padrão.
        listOf("01", "03", "07").forEach { assertEquals(fields.metas.getValue(it), view.metas.getValue(it), it) }
    }

    @Test fun `outras unidades nao mudam`() {
        val view = fields.forSector("UTI PEDIÁTRICA", "2026-11")
        assertEquals(F.fieldsWithPlaca().metas, view.metas)
        assertFalse("71" in view.metas)
        assertEquals(listOf("apresentam", "boletim", "bioimagem", "mudanca"), view.metas.getValue("02").map { it.key })
        assertEquals("Escala de MEWS na admissão", view.metas.getValue("06").single { it.key == "mews_adm" }.text)
    }

    @Test fun `percentual da Meta 02 neonatal usa as 8 perguntas e vai ao Dashboard como patientCommunication`() {
        val entries = listOf(
            neonatal(mapOf("02" to mapOf("apresentam" to "SIM", "vacinas" to "SIM", "preparo_alta" to "NÃO", "testes" to "NÃO SE APLICA"))),
            neonatal(mapOf("02" to mapOf("apresentam" to "SIM", "vacinas" to "NÃO", "preparo_alta" to "NÃO", "boletim" to "SIM"))),
        )
        val calculation = MonitoringCalculations.calculate(entries, fields, profiles = profiles)
        val meta02 = calculation.metas.getValue("02")
        assertEquals(listOf("apresentam", "testes", "amamentacao_ordenha", "vacinas", "licencas_beneficios", "cuidados_seguros_rn", "uso_sog_sng", "preparo_alta"), meta02.questions.map { it.key })
        // apresentam 100%, vacinas 50%, preparo_alta 0%; as sem resposta e o N/A ficam fora; a pergunta desativada (boletim) não conta.
        assertEquals(50.0, meta02.percent)
        assertEquals(50.0, calculation.result.complianceIndicator["patientCommunication"])
        assertEquals(1, meta02.questions.single { it.key == "testes" }.notApplicable)
        // O mesmo lançamento numa unidade padrão seria contado pelas perguntas padrão.
        val standard = MonitoringCalculations.calculate(entries.map { it.copy(sectorId = standardSector) }, fields, profiles = standardProfiles)
        assertEquals(listOf("apresentam", "boletim", "bioimagem", "mudanca"), standard.metas.getValue("02").questions.map { it.key })
        assertEquals(100.0, standard.result.complianceIndicator["patientCommunication"])
    }

    @Test fun `botao Usar no Dashboard escolhe pergunta da Meta 02 neonatal`() {
        val entries = listOf(neonatal(mapOf("02" to mapOf("apresentam" to "SIM", "vacinas" to "SIM"))), neonatal(mapOf("02" to mapOf("apresentam" to "SIM", "vacinas" to "NÃO"))))
        val chosen = MonitoringCalculations.calculate(entries, fields, mapOf("02" to "vacinas"), profiles)
        assertEquals(50.0, chosen.result.complianceIndicator["patientCommunication"])
        assertEquals(75.0, MonitoringCalculations.calculate(entries, fields, profiles = profiles).result.complianceIndicator["patientCommunication"])
    }

    @Test fun `Meta 7_1 fica fora do Dashboard, do progresso e da escolha e aparece so como contagem por pergunta`() {
        val withCare = neonatal(mapOf("71" to mapOf("lesao_mamas" to "SIM", "edemas" to "NÃO", "fototerapia" to "NÃO SE APLICA")))
        val withoutCare = neonatal(emptyMap())
        val calculation = MonitoringCalculations.calculate(listOf(withCare, neonatal(mapOf("71" to mapOf("lesao_mamas" to "NÃO", "edemas" to "NÃO")))), fields, profiles = profiles)
        assertEquals(MonitoringMetas.all, calculation.metas.keys.toList())
        assertEquals(MonitoringCalculations.calculate(listOf(withoutCare, withoutCare), fields, profiles = profiles).result, calculation.result)
        val care = calculation.specificCare!!
        assertNull(care.percent)
        val lesao = care.questions.single { it.key == "lesao_mamas" }
        assertEquals(1, lesao.yes); assertEquals(1, lesao.no); assertEquals(50.0, lesao.percent)
        val fototerapia = care.questions.single { it.key == "fototerapia" }
        assertEquals(0, fototerapia.yes + fototerapia.no); assertEquals(1, fototerapia.notApplicable); assertNull(fototerapia.percent)
        assertEquals(6, care.questions.size)
        // Progresso: só as seis metas de sempre; a 7.1 em branco, respondida ou "não se aplica" não muda nada.
        val quotas = MonitoringMetas.defaultQuotas
        val progress = MonitoringCalculations.progress(listOf(withCare), fields, quotas, "UTI NEONATAL", "2026-10")
        assertEquals(MonitoringMetas.all, progress.metas.keys.toList())
        assertEquals(progress, MonitoringCalculations.progress(listOf(withoutCare), fields, quotas, "UTI NEONATAL", "2026-10"))
        assertEquals(progress, MonitoringCalculations.progress(listOf(withCare.copy(notApplicable = mapOf("71" to true))), fields, quotas, "UTI NEONATAL", "2026-10"))
        assertEquals(quotas.values.sum(), progress.quota)
        assertFalse("71" in MonitoringMetas.choosable)
        // Painel só com unidade padrão: nenhum card da 7.1.
        assertNull(MonitoringCalculations.calculate(listOf(F.patient()), fields).specificCare)
        // "Não se aplica a este paciente" na 7.1 tira o paciente da contagem.
        val notApplicable = MonitoringCalculations.calculate(listOf(withCare.copy(notApplicable = mapOf("71" to true))), fields, profiles = profiles)
        assertEquals(0, notApplicable.specificCare!!.questions.sumOf { it.yes + it.no + it.notApplicable })
    }

    @Test fun `visao com unidades dos dois perfis mostra as perguntas dos dois e conta cada lancamento pela sua unidade`() {
        val entries = listOf(
            neonatal(mapOf("02" to mapOf("vacinas" to "SIM"), "71" to mapOf("edemas" to "SIM"))),
            F.patient(mapOf("02" to mapOf("boletim" to "NÃO"))),
        )
        val calculation = MonitoringCalculations.calculate(entries, fields, profiles = mixed)
        val keys =calculation.metas.getValue("02").questions.map { it.key }
        assertTrue(keys.containsAll(listOf("boletim", "vacinas", "apresentam")))
        assertEquals(1, calculation.metas.getValue("02").questions.single { it.key == "vacinas" }.yes)
        assertEquals(1, calculation.metas.getValue("02").questions.single { it.key == "boletim" }.no)
        assertEquals(1, calculation.specificCare!!.questions.single { it.key == "edemas" }.yes)
    }

    @Test fun `lancamento valida pela configuracao do perfil da unidade`() {
        val care = neonatal(mapOf("71" to mapOf("edemas" to "SIM"), "02" to mapOf("vacinas" to "NÃO SE APLICA")))
        care.validate(fields.forSector("UCINCO", "2026-10"))
        assertFailsWith<ValidationException> { care.validate(fields.forSector("UTI GERAL 1", "2026-11")) }
        assertFailsWith<ValidationException> { neonatal(mapOf("02" to mapOf("vacinas" to "TALVEZ"))).validate(fields.forSector("UCINCA", "2026-10")) }
        assertFailsWith<ValidationException> { neonatal(emptyMap(), mapOf("71" to true)).validate(fields.forSector("UTI GERAL 1", "2026-11")) }
        neonatal(emptyMap(), mapOf("71" to true)).validate(fields.forSector("UCINCA", "2026-10"))
        // Douglas, 09/11/2026: 3A aceita a Meta 7.1 desde outubro; setembro continua padrão.
        care.validate(fields.forSector("3A", "2026-10"))
        care.validate(fields.forSector("3A", "2026-11"))
        assertFailsWith<ValidationException> { care.validate(fields.forSector("3A", "2026-09")) }
    }

    @Test fun `editar um perfil gera a proxima versao sem mexer no outro e mantem as regras de hoje`() {
        val neonatalView = fields.profileMetas(MonitoringProfiles.neonatal)
        val proposed = neonatalView.mapValues { (meta, questions) ->
            if (meta == "71") questions.map { if (it.key == "edemas") it.copy(active = false) else it } + MonitoringQuestion("", "Pergunta nova fictícia", "yn")
            else questions
        }
        val revision = fields.revise(proposed, F.user, F.at, MonitoringProfiles.neonatal)
        assertEquals(fields.version + 1, revision.fields.version)
        assertEquals(fields.metas, revision.fields.metas)
        assertFalse(revision.fields.neonatal.getValue("71").single { it.key == "edemas" }.active)
        assertEquals(7, revision.fields.neonatal.getValue("71").size)
        assertEquals(listOf("Neonatal · M7.1: desativou \"Edemas\"", "Neonatal · M7.1: nova pergunta \"Pergunta nova fictícia\""), revision.changes)
        // Editar o padrão não mexe no neonatal.
        val standard = fields.revise(fields.metas.mapValues { (_, q) -> q }, F.user, F.at)
        assertEquals(fields.neonatal, standard.fields.neonatal)
        // Nunca apagar; a 7.1 só no neonatal; perfil inválido.
        assertFailsWith<ValidationException> { fields.revise(proposed + ("02" to proposed.getValue("02").drop(1)), F.user, F.at, MonitoringProfiles.neonatal) }
        assertFailsWith<ValidationException> { fields.revise(neonatalView, F.user, F.at) }
        assertFailsWith<ValidationException> { fields.revise(fields.metas, F.user, F.at, "outro") }
        // Trava: a pergunta travada do padrão (diária da Meta 06) continua travada no neonatal, só o texto muda.
        val locked = neonatalView.getValue("06").single { it.key == "diaria" }
        assertTrue(locked.locked)
        assertFailsWith<ValidationException> { fields.revise(neonatalView + ("06" to neonatalView.getValue("06").map { if (it.key == "diaria") it.copy(active = false) else it }), F.user, F.at, MonitoringProfiles.neonatal) }
        fields.revise(neonatalView + ("06" to neonatalView.getValue("06").map { if (it.key == "diaria") it.copy(text = "Escala diária (texto novo)") else it }), F.user, F.at, MonitoringProfiles.neonatal)
    }

    @Test fun `configuracao antiga sem perfil neonatal continua valendo para todas as unidades`() {
        val old = F.fieldsWithPlaca()
        assertEquals(old.metas, old.forSector("UTI NEONATAL", "2026-10").metas)
        val calculation = MonitoringCalculations.calculate(listOf(neonatal(mapOf("02" to mapOf("boletim" to "SIM")))), old, profiles = profiles)
        assertEquals(100.0, calculation.result.complianceIndicator["patientCommunication"])
        assertNull(calculation.specificCare)
    }

    // ---- Carregar planilha ----
    private fun row(number: Int, vararg cells: String) = ImportRow(number, cells.map { ImportCell(it) })

    @Test fun `planilha traz as colunas novas da Meta 02 e PEWS para a unidade neonatal e respostas em minusculo valem`() {
        val titles02 = listOf("PROFISSIONAIS APRESENTAM-SE AO PACIENTE / ACOMPANHANTE?", "*TESTES (OLHINHO, CORAÇÃOZINHO, LINGUINHA, PEZINHO, ORELHINHA)", "AMAMENTAÇÃO / ORDENHA",
            "VACINAS", "LICENÇAS / BENEFICIOS / CERTIDÃO NASCIMENTO", "CUIDADOS SEGUROS COM RN (BANHO / TROCA DE FRALDAS / SINAIS DE RISCO Á VIDA DO RN)", "EM USO DE SOG / SNG", "PREPARO PARA ALTA HOSPITALAR")
        fun sheet(meta: String, unit: String, titles: List<String>, answers: List<String>) = ImportSheet("META $meta", listOf(
            row(1, "UNIDADE", "REGISTRO", "NOME", *titles.toTypedArray(), "RESPONSÁVEL PELO LANÇAMENTO", "", "TOTAL"),
            row(2, unit, "12345", "Pessoa Ficticia", *answers.toTypedArray(), "Colaboradora Ficticia"),
        ))
        val reading = MonitoringWorkbookImport.read(listOf(
            sheet("02", "UTI NEONATAL", titles02, listOf("sim", "SIM", "não", "Sim", "n/a", "SIM", "NÃO", "sim")),
            sheet("06", "UTI NEONATAL", listOf("ESCALA DE PEWS NA ADMISSÃO"), listOf("PONTUAÇÃO 1")),
        ), fields, profileOf = legacyProfileOf())
        val answers = reading.patients.single().answers
        assertEquals(mapOf("apresentam" to "SIM", "testes" to "SIM", "amamentacao_ordenha" to "NÃO", "vacinas" to "SIM", "licencas_beneficios" to "NÃO SE APLICA",
            "cuidados_seguros_rn" to "SIM", "uso_sog_sng" to "NÃO", "preparo_alta" to "SIM"), answers["02"])
        assertEquals(mapOf("mews_adm" to "PONTUAÇÃO 1"), answers["06"])
        assertTrue(reading.issues.none { it.message.startsWith("Colunas não reconhecidas") }, reading.issues.toString())
        // As respostas importadas passam na validação do perfil neonatal.
        MonitoringEntryData("patient", "2026-10", neonatalSector, "PF", "12345", answers = answers).validate(fields.forSector("UTI NEONATAL", "2026-10"))
        // Na unidade padrão, as colunas novas não valem: nada é gravado delas (nada muda nas demais unidades).
        val standard = MonitoringWorkbookImport.read(listOf(sheet("02", "UTI PEDIÁTRICA", titles02.take(2), listOf("sim", "SIM"))), fields, profileOf = legacyProfileOf())
        assertEquals(mapOf("apresentam" to "SIM"), standard.patients.single().answers["02"])
        val pews = MonitoringWorkbookImport.read(listOf(sheet("06", "UTI PEDIÁTRICA", listOf("ESCALA DE PEWS NA ADMISSÃO"), listOf("PONTUAÇÃO 1"))), fields, profileOf = legacyProfileOf())
        assertTrue(pews.patients.single().answers["06"].orEmpty().isEmpty())
    }

    @Test fun `planilha da 3B usa o perfil padrao em 2026-10 e o neonatal em 2026-11`() {
        val titles02 = listOf("PROFISSIONAIS APRESENTAM-SE AO PACIENTE / ACOMPANHANTE?", "VACINAS")
        val meta02 = ImportSheet("META 02", listOf(
            row(1, "UNIDADE", "REGISTRO", "NOME", *titles02.toTypedArray(), "RESPONSÁVEL PELO LANÇAMENTO", "", "TOTAL"),
            row(2, "3B", "12345", "Pessoa Ficticia", "sim", "SIM", "Colaboradora Ficticia"),
        ))
        val care = ImportSheet("AVALIAÇÃO DE CUIDADOS ESPECIFICOS", listOf(
            row(1, "NOME", "DATA DE ADMISSÃO", "UNIDADE", "REGISTRO", "EDEMAS"),
            row(2, "Pessoa Ficticia", "", "3B", "12345", "sim"),
        ))
        val october = MonitoringWorkbookImport.read(listOf(meta02, care), fields, profileCompetence = "2026-10", profileOf = legacyProfileOf())
        assertEquals(mapOf("apresentam" to "SIM"), october.patients.single().answers["02"])
        assertNull(october.patients.single().answers["71"])
        assertTrue(october.issues.any { it.message.startsWith("Meta 7.1 é só das unidades neonatais") })
        val november = MonitoringWorkbookImport.read(listOf(meta02, care), fields, profileCompetence = "2026-11", profileOf = legacyProfileOf())
        assertEquals(mapOf("apresentam" to "SIM", "vacinas" to "SIM"), november.patients.single().answers["02"])
        assertEquals(mapOf("edemas" to "SIM"), november.patients.single().answers["71"])
        assertTrue(november.issues.none { it.message.startsWith("Meta 7.1 é só das unidades neonatais") })
    }

    @Test fun `aba de cuidados especificos casa pelo registro, usa a unidade das outras abas e avisa quando nao acha`() {
        val titles = listOf("PRESENÇA DE LESÃO EM MAMAS", "MAMAS TURGIDAS", "EDEMAS", "RN EM USO DE FOTOTERAPIA", "FERIDA OPERATÓRIA (SE COMPLICAÇÕES)", "RECEBEU ORIENTAÇÃO REFERENTE A AMAMAMENTAÇÃO PARA MITIGAR PROVÁVEIS LESÕES")
        val care = ImportSheet("AVALIAÇÃO DE CUIDADOS ESPECIFICOS", listOf(
            row(1, "NOME", "DATA DE ADMISSÃO", "UNIDADE", "REGISTRO", *titles.toTypedArray()),
            row(2, "Pessoa Ficticia", "", "UTI NEONATAL", "12345", "sim", "não", "SIM", "n/a", "NÃO", "sim"),
            row(3, "Outra Ficticia", "", "", "777", "sim", "", "", "", "", ""),
            row(4, "Terceira Ficticia", "", "", "888", "sim", "", "", "", "", ""),
        ))
        val meta01 = ImportSheet("META 01", listOf(
            row(1, "UNIDADE", "REGISTRO", "NOME", "PULSEIRA", "RESPONSÁVEL PELO LANÇAMENTO"),
            row(2, "UCINCO", "777", "Outra Ficticia", "SIM", "Colaboradora Ficticia"),
        ))
        val reading = MonitoringWorkbookImport.read(listOf(meta01, care), fields, profileOf = legacyProfileOf())
        val byRecord = reading.patients.associateBy { it.record }
        assertEquals(mapOf("lesao_mamas" to "SIM", "mamas_turgidas" to "NÃO", "edemas" to "SIM", "fototerapia" to "NÃO SE APLICA", "ferida_operatoria" to "NÃO", "orientacao_amamentacao" to "SIM"),
            byRecord.getValue("12345").answers["71"])
        assertEquals("UTI NEONATAL", byRecord.getValue("12345").unit)
        // Sem unidade na aba 7.1: usa a do mesmo registro nas outras abas.
        assertEquals("UCINCO", byRecord.getValue("777").unit)
        assertEquals(mapOf("lesao_mamas" to "SIM"), byRecord.getValue("777").answers["71"])
        assertEquals(setOf("777", "12345"), byRecord.keys)
        // Não achou a unidade: aviso, e o paciente não entra.
        assertTrue(reading.issues.any { it.blocking && it.message == "Paciente sem unidade; não entrou" && it.row == 4 })
        assertEquals(2, reading.metaSheets)
        assertTrue(reading.issues.none { it.message.startsWith("Colunas não reconhecidas") })
        // Em unidade padrão a aba 7.1 não vale.
        val standardCare = care.copy(rows = listOf(care.rows[0], row(2, "Pessoa Ficticia", "", "UTI PEDIÁTRICA", "12345", "sim", "não", "SIM", "n/a", "NÃO", "sim")))
        val standard = MonitoringWorkbookImport.read(listOf(standardCare), fields, profileOf = legacyProfileOf())
        assertTrue(standard.patients.single().answers.isEmpty())
        assertTrue(standard.issues.any { it.message.startsWith("Meta 7.1 é só das unidades neonatais") })
    }

    @Test fun `recarga da aba 7_1 nao apaga com branco e usa id estavel`() {
        val old = neonatal(mapOf("71" to mapOf("lesao_mamas" to "SIM", "edemas" to "NÃO")))
        val reload = MonitoringWorkbookImport.reload(old, neonatal(mapOf("71" to mapOf("lesao_mamas" to "", "mamas_turgidas" to "SIM"))))
        assertEquals(mapOf("lesao_mamas" to "SIM", "edemas" to "NÃO", "mamas_turgidas" to "SIM"), reload.data.answers["71"])
        assertEquals(1, reload.filled)
        assertEquals(MonitoringWorkbookImport.patientId("2026-10", neonatalSector, F.user.id, "12345"), MonitoringWorkbookImport.patientId("2026-10", neonatalSector, F.user.id, "12345"))
    }
}
