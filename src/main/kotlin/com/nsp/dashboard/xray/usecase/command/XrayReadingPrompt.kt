package com.nsp.dashboard.xray.usecase.command

import com.nsp.dashboard.xray.domain.*
import com.nsp.dashboard.xray.usecase.port.XrayReadingCodecPort

class XrayReadingPrompt(private val codec: XrayReadingCodecPort) {
    fun create(full: XrayFullRun): String {
        val r = full.run; val a = r.analysis
        val slim = linkedMapOf<String, Any?>(
            "escopo" to r.scopeLabel, "mesesAnalisados" to a.months.map { XrayNumbers.months[it - 1] }, "mesesAindaSemCarga" to a.notLoaded.map { XrayNumbers.months[it - 1] },
            "metricas" to linkedMapOf("completudeDosCampos" to a.metrics.completude, "notificacoesConciliadas" to a.metrics.conciliacao, "indicadoresNaMeta" to a.metrics.naMeta, "achadosPorAnalise" to a.metrics.byDim),
            "prioridades" to a.priorities.map { p -> linkedMapOf("sector_id" to p.sectorId, "sector" to p.sector, "key" to p.key, "indicator" to p.indicator, "value" to p.value, "month" to p.month, "target" to p.target, "score" to p.score, "reasons" to p.reasons) },
            "achados" to full.findings.take(60).map { tracked -> val f = tracked.occurrence.finding
                linkedMapOf("analise" to XrayNumbers.dimensions[f.dimension], "gravidade" to XrayNumbers.severityLabels[f.severity], "unidade" to f.sector, "indicador" to f.indicator, "periodo" to f.period, "titulo" to f.title, "detalhe" to f.detail).apply {
                    tracked.track?.let { put("situacao", XrayNumbers.statuses[it.status]) }
                }
            })
        return """Você é analista do Núcleo de Segurança do Paciente (NSP) do Hospital Geral Roberto Santos.
O sistema rodou um Raio-X dos indicadores e encontrou os achados abaixo. Escreva em português do Brasil, para a gestão, uma leitura que explique o que os dados demonstram.
Regras:
- Use SOMENTE os números e fatos dos dados abaixo. Não invente números, nomes, causas confirmadas nem eventos.
- Separe o que os dados MOSTRAM do que são HIPÓTESES a investigar (escreva hipóteses como possibilidades, nunca como certeza).
- Diga quais INFORMAÇÕES AINDA FALTAM para concluir cada análise.
- Metas: 80% na maioria dos indicadores e 95% na avaliação de risco na admissão. "pts" = pontos percentuais.
- Se houver inconsistências de dados, diga que elas precisam ser corrigidas antes de concluir sobre o desempenho.
Responda APENAS com um JSON válido, sem texto antes ou depois, no formato:
{"resumo": "um parágrafo de 4 a 6 frases", "leituras": [{"tema": "título curto", "mostra": "o que os dados demonstram, 1 a 3 frases", "hipoteses": ["2 a 4 hipóteses"], "faltam": ["1 a 3 informações que faltam"]}], "prioridades": ["3 a 6 ações priorizadas"]}
De 3 a 6 leituras.

DADOS DO RAIO-X:
""" + codec.stringify(slim)
    }
}
