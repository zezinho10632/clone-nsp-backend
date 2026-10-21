package com.nsp.dashboard.xray.domain

import com.nsp.dashboard.xray.domain.XrayNumbers.lc
import com.nsp.dashboard.xray.domain.XrayNumbers.pct

object XrayRuleReading {
    private val hypotheses = mapOf(
        "pulseira" to (listOf("falta de pulseiras ou impressora de etiquetas", "troca de pulseira após procedimento sem reposição", "pacientes transferidos sem conferência na chegada") to listOf("quantos pacientes foram avaliados no mês", "se o problema é falta da pulseira ou dado incompleto nela")),
        "comunicacao" to (listOf("passagem de plantão sem roteiro padronizado", "equipe nova ou rodízio alto", "paciente e família pouco orientados sobre o próprio cuidado") to listOf("quem respondeu a pergunta (paciente ou acompanhante)", "em quais turnos a falha aparece")),
        "medicacao" to (listOf("prescrição ou rótulo incompleto na farmácia", "diluição preparada fora do posto sem etiqueta", "conferência dos certos da medicação não feita à beira-leito") to listOf("quantas medicações em infusão foram conferidas", "que campo do rótulo falhou mais")),
        "higiene" to (listOf("falta de insumos (álcool gel, sabão, papel) ou pias inacessíveis", "aumento da carga de trabalho ou da ocupação", "mudança de observador ou de método de observação", "profissionais novos sem treinamento") to listOf("número de oportunidades observadas no mês", "resultado por categoria profissional e por momento da OMS", "quem fez a observação")),
        "queda_adm" to (listOf("escala de Morse não aplicada nas primeiras 24 horas", "admissões em horário de maior movimento", "impresso ou campo do prontuário pouco visível") to listOf("horário das admissões não avaliadas", "quantas admissões houve no mês")),
        "queda_dia" to (listOf("reavaliação diária esquecida após a admissão", "escala não registrada em finais de semana", "falta de lembrete no prontuário") to listOf("em quais dias da semana a avaliação falha", "tempo médio de internação")),
        "lp_adm" to (listOf("escala de Braden não aplicada na admissão", "admissões em horário de maior movimento", "dúvida sobre quem aplica a escala") to listOf("horário das admissões não avaliadas", "quantas admissões houve no mês")),
        "lp_dia" to (listOf("reavaliação diária não registrada", "falta de colchão ou coxins limita o plano de cuidado e desestimula o registro", "rodízio da equipe") to listOf("em quais turnos a avaliação falha", "quantos pacientes de alto risco estavam internados"))
    )
    fun read(r: XrayAnalysis, scopeLabel: String? = null): XrayReading {
        val f = r.findings
        fun by(d: String) = f.filter { it.dimension == d && it.severity != "positivo" }
        val cons = by("consistencia"); val desc = by("desempenho"); val prob = by("problemas")
        val pos = f.filter { it.severity == "positivo" }; val m = r.metrics
        val readings = mutableListOf<XrayReadingSection>()
        if (cons.isNotEmpty()) {
            val notif = cons.filter { Regex("NOTIFICACOES|SEM_TOTAL|DENOMINADOR|AUTO|PERCENTUAL|EVENTO").containsMatchIn(it.code) }
            val gaps = cons.filter { Regex("SEM_DADOS|CAMPO_VAZIO|UNIDADE_SEM").containsMatchIn(it.code) }
            val shows = ("${cons.size} ${if (cons.size == 1) "inconsistência foi encontrada" else "inconsistências foram encontradas"}${if (m.completude != null) "; ${pct(m.completude)} dos campos esperados estão preenchidos" else ""}${if (m.conciliacao != null) " e ${pct(m.conciliacao)} dos meses com notificações batem entre o total e as bases detalhadas" else ""}. ${if (notif.isNotEmpty()) "${notif.size} envolvem notificações" else ""}${if (notif.isNotEmpty() && gaps.isNotEmpty()) " e " else ""}${if (gaps.isNotEmpty()) "${gaps.size} são falta de lançamento" else ""}.").replaceFirst(Regex("\\.\\s*\\."), ".").replaceFirst(" .", ".")
            readings += XrayReadingSection("Qualidade dos dados", shows, buildList {
                if (notif.isNotEmpty()) { add("planilha de notificações lançada antes do fechamento do mês, com notificações chegando depois"); add("notificação classificada em uma base e não nas outras") }
                if (gaps.isNotEmpty()) add("planilha do mês não carregada ou carregada só em parte")
                add("lançamento manual sem conferência por uma segunda pessoa")
            }, listOf("a planilha de origem de cada mês apontado", "quem lançou cada mês (está na Auditoria)"))
        }
        val pri = r.priorities; val seen = mutableSetOf<String>()
        for (p in pri) {
            if (p.key in seen || readings.size >= 5) continue
            seen += p.key
            val same = pri.filter { it.key == p.key }; val (hip, missing) = hypotheses[p.key] ?: (emptyList<String>() to emptyList())
            readings += XrayReadingSection(p.indicator,
                if (same.size > 1) "${same.size} unidades precisam de atenção em ${lc(p.indicator)}: ${same.joinToString(", ") { "${it.sector} (${pct(it.value)})" }}. Meta de ${p.target}%. Na ${p.sector}: ${p.reasons.joinToString("; ")}." else "Na ${p.sector}, ${lc(p.indicator)}: ${p.reasons.joinToString("; ")}. Meta de ${p.target}%.", hip, missing)
        }
        val multi = prob.filter { it.code == "REINCIDENCIA" && Regex("^\\d+ indicadores").containsMatchIn(it.indicator ?: "") }.sortedByDescending { XrayNumbers.severities.getValue(it.severity) }
        if (multi.isNotEmpty()) readings += XrayReadingSection("Unidades com resultados insatisfatórios repetidos", "${multi.size} ${if (multi.size == 1) "unidade tem" else "unidades têm"} dois ou mais indicadores abaixo da meta em pelo menos 3 dos últimos 4 meses: ${multi.take(6).joinToString(", ") { "${it.sector} (${it.indicator})" }}${if (multi.size > 6) " e outras" else ""}.", listOf("problema de processo da unidade, não de um indicador isolado (equipe, liderança, carga de trabalho)", "unidade que passou por mudança recente (reforma, troca de equipe, perfil de pacientes)"), listOf("ocupação e quadro de pessoal da unidade no período", "mudanças ocorridas na unidade nos últimos meses"))
        val crit = f.count { it.severity == "critica" }; val total = cons.size + desc.size + prob.size
        val summary = buildList {
            add("O Raio-X de ${scopeLabel ?: "período"} encontrou $total ${if (total == 1) "ponto" else "pontos"} para conferência: ${cons.size} de consistência, ${desc.size} de desempenho e ${prob.size} problemas que cruzam informações${if (crit > 0) ", sendo $crit ${if (crit == 1) "crítico" else "críticos"}" else ""}.")
            if (m.naMeta != null) add("No último mês com dado, ${pct(m.naMeta)} dos indicadores de conformidade das unidades estão na meta.")
            pri.firstOrNull()?.let { add("A prioridade é ${lc(it.indicator)} na ${it.sector}: ${it.reasons.joinToString(", ")}.") }
            add(if (cons.isNotEmpty()) "Antes de discutir resultado, vale corrigir as inconsistências apontadas: elas mudam os números que a gestão vê." else "Os dados estão completos e coerentes, então os resultados podem ser discutidos com segurança.")
            if (pos.isNotEmpty()) add("Há ${pos.size} ${if (pos.size == 1) "destaque positivo" else "destaques positivos"} para reconhecer com as equipes.")
        }.joinToString(" ")
        val priorities = (f.filter { it.severity == "critica" }.take(3).map { "${it.sector?.let { s -> "$s: " } ?: ""}${it.title}." } + pri.take(4).map { "${it.sector}: ${lc(it.indicator)} em ${pct(it.value)} (meta ${it.target}%)." }).take(6).ifEmpty { listOf("Manter o acompanhamento mensal; nenhum ponto crítico no período.") }
        return XrayReading(summary, readings, priorities)
    }
}
