package com.nsp.dashboard.reporting.adapter.ai

import com.nsp.dashboard.reporting.usecase.port.ReportKnowledgePort

class ClasspathReportKnowledge : ReportKnowledgePort {
    private val sections: Map<String, String> = requireNotNull(javaClass.getResourceAsStream("/reporting/knowledge/indicadores.md"))
        .bufferedReader(Charsets.UTF_8).use { it.readText() }.let { content ->
            Regex("""(?m)^## (\w+)\s*$""").findAll(content).toList().let { headings ->
                headings.mapIndexed { index, heading ->
                    heading.groupValues[1] to content.substring(heading.range.first,
                        headings.getOrNull(index + 1)?.range?.first ?: content.length).trim()
                }.toMap()
            }
        }
    override fun excerptsFor(indicatorKeys: Set<String>): List<String> =
        (indicatorKeys.sorted() + "situacao").distinct().mapNotNull(sections::get)
}
