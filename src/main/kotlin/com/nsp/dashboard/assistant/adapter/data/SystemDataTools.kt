package com.nsp.dashboard.assistant.adapter.data

import com.nsp.dashboard.assistant.usecase.port.AssistantDataPort
import com.nsp.dashboard.assistant.usecase.port.AssistantTool
import com.nsp.dashboard.assistant.usecase.port.AssistantToolParam
import com.nsp.dashboard.birth.domain.BirthFilter
import com.nsp.dashboard.birth.usecase.query.GetBirthStatsQuery
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.indicators.domain.IndicatorKind
import com.nsp.dashboard.indicators.usecase.query.ListRiskSumIssuesQuery
import com.nsp.dashboard.monitoring.usecase.query.GetMonitoringDistributionQuery
import com.nsp.dashboard.monitoring.usecase.query.GetMonitoringPanelQuery
import com.nsp.dashboard.monitoring.usecase.query.GetMyMonitoringQuery
import com.nsp.dashboard.monitoring.usecase.query.MonitoringUnitView
import com.nsp.dashboard.organization.usecase.query.ListSectorsQuery
import com.nsp.dashboard.reporting.usecase.query.GetDashboardReportQuery
import com.nsp.dashboard.shared.domain.AccessDeniedException
import com.nsp.dashboard.shared.domain.SameName
import com.nsp.dashboard.surgery.domain.SurgeryFilter
import com.nsp.dashboard.surgery.usecase.query.GetSurgeryStatsQuery
import org.slf4j.LoggerFactory
import org.springframework.data.domain.PageRequest
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper
import java.util.UUID

/**
 * Consultas que o assistente pode fazer. Cada uma chama a leitura do próprio contexto e confere o mesmo acesso
 * que a tela exige; nada aqui grava.
 */
class SystemDataTools(
    private val current: CurrentUserProvider, private val mapper: ObjectMapper, private val sectors: ListSectorsQuery,
    private val dashboard: GetDashboardReportQuery, private val panel: GetMonitoringPanelQuery,
    private val distribution: GetMonitoringDistributionQuery, private val mine: GetMyMonitoringQuery,
    private val surgery: GetSurgeryStatsQuery, private val birth: GetBirthStatsQuery, private val riskSums: ListRiskSumIssuesQuery,
) : AssistantDataPort {
    private val log = LoggerFactory.getLogger(javaClass)
    private val unit = AssistantToolParam("unidade", "string", "nome da unidade/setor como a pessoa escreveu; omita para o hospital todo", false)
    private val competence = AssistantToolParam("competencia", "string", "mês no formato AAAA-MM")

    override val tools = listOf(
        AssistantTool("listar_unidades", "Lista os nomes das unidades (setores) cadastradas."),
        AssistantTool("indicadores_do_dashboard", "Números do Dashboard (Gestão à Vista) por mês: indicadores de conformidade, risco de queda, " +
            "lesão por pressão, total de notificações, auto-notificação, eventos adversos e notificações por classificação, descrição e categoria profissional. " +
            "Em vários meses, some as quantidades; o percentual de auto-notificação do período é a soma das auto ÷ a soma do total.",
            listOf(AssistantToolParam("ano", "integer", "ano, ex. 2026"), AssistantToolParam("mes_inicio", "integer", "1 a 12"),
                AssistantToolParam("mes_fim", "integer", "1 a 12; igual ao início para um mês só"), unit)),
        AssistantTool("painel_monitoramento", "Resultados do monitoramento das metas num mês: percentual por meta e por pergunta, higiene das mãos, " +
            "riscos e o andamento de cada unidade (lançados/cota, enviada).", listOf(competence, unit)),
        AssistantTool("distribuicao_monitoramento", "Quem é responsável por cada unidade no monitoramento do mês, cotas por meta e se a unidade já foi enviada.",
            listOf(competence)),
        AssistantTool("meu_monitoramento", "Unidades do monitoramento de quem está perguntando no mês, com quanto já lançou de cada meta.", listOf(competence)),
        AssistantTool("cirurgia_segura_resumo", "Resumo da Cirurgia Segura: total de checklists, conformidade, por mês, por momento, piores itens.",
            listOf(AssistantToolParam("de", "string", "competência inicial AAAA-MM", false), AssistantToolParam("ate", "string", "competência final AAAA-MM", false))),
        AssistantTool("parto_seguro_resumo", "Resumo do Parto Seguro: total de checklists, preenchimento, conformidade, por mês, por momento, piores itens.",
            listOf(AssistantToolParam("de", "string", "competência inicial AAAA-MM", false), AssistantToolParam("ate", "string", "competência final AAAA-MM", false))),
        AssistantTool("riscos_que_nao_fecham", "Lançamentos de Indicadores (Queda e LP) em que a soma dos níveis de risco não dá 100% " +
            "(folga de 1 ponto pelo arredondamento), com unidade, mês e a soma. Soma 0 aqui quer dizer Avaliados preenchido e níveis em branco. O sistema só avisa: não sabe qual número está errado; quem corrige é a equipe na tela Indicadores.",
            listOf(AssistantToolParam("tipo", "string", "queda ou lp; omita para os dois", false))),
    )

    override fun run(name: String, argumentsJson: String): String = try {
        val args = runCatching { mapper.readTree(argumentsJson.ifBlank { "{}" }) }.getOrElse { mapper.createObjectNode() }
        val result: Any = when (name) {
            "listar_unidades" -> allSectors().filter { it.third }.map { it.second }
            "indicadores_do_dashboard" -> dashboard(args)
            "painel_monitoramento" -> panel(args)
            "distribuicao_monitoramento" -> allSectors().associate { it.first to it.second }.let { names -> distribution.execute(args.text("competencia")).map {
                mapOf("unidade" to (names[it.sectorId] ?: it.sectorId.toString()), "responsavel" to it.responsible.name, "cotas" to it.quotas, "extras" to it.extra.size,
                    "enviada" to it.sent?.let { sent -> mapOf("em" to sent.at.toString(), "por" to sent.byName, "lancados" to sent.done, "cota" to sent.quota) })
            } }
            "meu_monitoramento" -> mine.execute(args.text("competencia")).map(::unitSummary)
            "cirurgia_segura_resumo" -> surgery.execute(SurgeryFilter(args.param("de"), args.param("ate"))).let {
                mapOf("competencias" to it.competences, "total" to it.total, "conformidade" to it.compliance, "completos" to it.complete, "emAndamento" to it.inProgress,
                    "perfeitos" to it.perfect, "porMes" to it.byMonth, "momentos" to it.moments.map { m -> mapOf("momento" to m.title, "geral" to m.overall) },
                    "unidades" to it.units, "pioresItens" to it.worst.take(8), "qualidade" to it.quality)
            }
            "parto_seguro_resumo" -> birth.execute(BirthFilter(args.param("de"), args.param("ate"))).let {
                mapOf("competencias" to it.competences, "total" to it.total, "preenchimento" to it.fill, "conformidade" to it.compliance, "completos" to it.complete,
                    "completosPct" to it.completePct, "emBranco" to it.blank, "parciais" to it.partial, "porMes" to it.byMonth,
                    "momentos" to it.moments.map { m -> mapOf("momento" to m.moment, "preenchimento" to m.fill, "conformidade" to m.compliance) },
                    "pioresItens" to it.worst.take(8), "responsaveis" to it.responsibles)
            }
            "riscos_que_nao_fecham" -> riskSumIssues(args.param("tipo"))
            else -> return "Ferramenta desconhecida: $name"
        }
        mapper.writeValueAsString(result).let { if (it.length > 24_000) it.take(24_000) + "… (cortado)" else it }
    } catch (_: AccessDeniedException) {
        "Sem acesso: o perfil de quem pergunta não pode ver esses dados."
    } catch (ex: IllegalArgumentException) {
        "Não consegui consultar: ${ex.message}"
    } catch (ex: Exception) {
        log.warn("Ferramenta do assistente falhou: tool={}, type={}", name, ex.javaClass.simpleName)
        ex.message?.takeIf { it.length < 200 }?.let { "Não consegui consultar: $it" } ?: "Não consegui consultar agora."
    }

    private fun dashboard(args: JsonNode): Any {
        val user = current.require()
        if (!user.has("REPORT_VIEW") || !user.has("DASHBOARD_VIEW")) throw AccessDeniedException()
        val year = args.path("ano").asInt(0)
        val start = args.path("mes_inicio").asInt(1).coerceIn(1, 12)
        val end = args.path("mes_fim").asInt(start).coerceIn(start, 12)
        val sector = args.param("unidade")?.let { resolve(it) ?: return "Unidade \"$it\" não encontrada. Unidades: ${allSectors().filter { s -> s.third }.joinToString { s -> s.second }}" }
        val report = dashboard.execute(listOf(year), sector?.first).single()
        return mapOf("ano" to year, "unidade" to (sector?.second ?: "Geral (todas as unidades)"),
            "meses" to report.periods.filter { (it["month"] as Int) in start..end }.map { period -> selfShare(period).filterValues { it != null && it != emptyList<Any>() } })
    }

    /** Pedido do cliente: auto-notificação = auto ÷ total de notificações (como no Dashboard), não a média dos percentuais gravados. */
    private fun selfShare(period: Map<String, Any?>): Map<String, Any?> {
        val self = (period["selfNotification"] as? Map<*, *>)?.get("notificationQuantity") as? Number
        val total = (period["notificationsTotal"] as? Map<*, *>)?.get("totalQuantity") as? Number
        val share = if (self != null && total != null && total.toDouble() > 0) Math.round(self.toDouble() / total.toDouble() * 1000) / 10.0 else null
        // Nomes como no cartão "EVENTOS ADVERSOS" do Dashboard: casos · notificações.
        val adverse = (period["adverseEvent"] as? Map<*, *>)?.let { mapOf("casos" to it["quantityCases"], "notificacoes" to it["quantityNotifications"]) }
        return period - "adverseEvent" + ("eventosAdversos" to adverse) +
            ("selfNotification" to self?.let { mapOf("notificationQuantity" to it, "percentualSobreTotal" to share) })
    }

    private fun panel(args: JsonNode): Any {
        val sector = args.param("unidade")?.let { resolve(it) ?: return "Unidade \"$it\" não encontrada." }
        val result = panel.execute(args.text("competencia"), sector?.first)
        val calculation = result.calculation
        return mapOf("competencia" to args.text("competencia"), "unidade" to (sector?.second ?: "todas"), "registros" to result.records.size,
            "metas" to calculation.metas.mapValues { (_, meta) -> mapOf("percentual" to meta.percent,
                "perguntas" to meta.questions.map { q -> mapOf("pergunta" to q.text, "sim" to q.yes, "nao" to q.no, "naoSeAplica" to q.notApplicable) }) },
            "higiene" to mapOf("observadas" to calculation.hygiene.total.observed, "higienizadas" to calculation.hygiene.total.cleaned,
                "percentual" to calculation.hygiene.total.percent, "tecnicaCorreta" to calculation.hygiene.correctTechnique,
                "adornosPercentual" to calculation.hygiene.adornmentPercent,
                "porProfissional" to calculation.hygiene.byProfessional.mapValues { it.value.percent }, "porMomento" to calculation.hygiene.byMoment.mapValues { it.value.percent }),
            "riscoQueda" to calculation.fallRisk, "riscoLesaoPressao" to calculation.pressureInjuryRisk, "indicadores" to calculation.result,
            "unidades" to result.snapshot.units.map(::unitSummary))
    }

    private fun riskSumIssues(type: String?): Any {
        val user = current.require()
        val all = listOf(Triple(IndicatorKind.FALL_RISK, "queda", "FALL_RISK_INDICATOR_VIEW"), Triple(IndicatorKind.PRESSURE_INJURY, "lp", "PRESSURE_INJURY_INDICATOR_VIEW"))
        // "queda", "LP", "lesão por pressão"; tipo que não reconhece traz os dois.
        val wanted = type?.let { SameName.key(it) }
        val kinds = all.filter { wanted == null || wanted.startsWith(it.second.uppercase()) || (it.second == "lp" && wanted.startsWith("LES")) }.ifEmpty { all }
        if (kinds.none { user.has(it.third) }) throw AccessDeniedException()
        return kinds.filter { user.has(it.third) }.associate { (kind, label, _) ->
            val issues = riskSums.execute(kind)
            label to mapOf("total" to issues.size, "lancamentos" to issues.take(60).map { mapOf("unidade" to it.sectorName, "mes" to "%04d-%02d".format(it.year, it.month), "soma" to it.sum) })
        }
    }

    private fun unitSummary(view: MonitoringUnitView) = mapOf("unidade" to view.sector.name, "responsavel" to view.distribution.responsible.name,
        "lancados" to view.progress.done, "cota" to view.progress.quota, "porMeta" to view.progress.metas.mapValues { "${it.value.done}/${it.value.quota}" },
        "enviada" to (view.distribution.sent != null), "fechada" to view.closed)

    private fun allSectors(): List<Triple<UUID, String, Boolean>> = sectors.execute(PageRequest.of(0, 1000)).content.map { Triple(it.id, it.name, it.active) }
    private fun resolve(name: String): Pair<UUID, String>? {
        val key = SameName.key(name)
        val all = allSectors()
        val found = all.firstOrNull { SameName.key(it.second) == key }
            ?: all.filter { it.third && SameName.key(it.second).contains(key) }.singleOrNull()
            ?: all.filter { it.third && key.split(' ').all { word -> SameName.key(it.second).split(' ').any { part -> part.startsWith(word) } } }.singleOrNull()
        return found?.let { it.first to it.second }
    }

    private fun JsonNode.text(field: String) = param(field) ?: throw IllegalArgumentException("informe $field")
    private fun JsonNode.param(field: String) = path(field).takeIf { it.isString }?.asString()?.trim()?.ifEmpty { null }
}
