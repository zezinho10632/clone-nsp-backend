package com.nsp.dashboard.reporting.usecase.port

fun interface ReportKnowledgePort {
    fun excerptsFor(indicatorKeys: Set<String>): List<String>
}
