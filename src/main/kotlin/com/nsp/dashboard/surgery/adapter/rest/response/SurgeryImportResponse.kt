package com.nsp.dashboard.surgery.adapter.rest.response

data class SurgeryImportResponse(val months: List<SurgeryImportMonthResponse>, val issues: List<SurgeryImportIssueResponse>, val sectors: List<SurgeryImportSectorResponse>)
data class SurgeryImportMonthResponse(val competence: String, val created: Int, val updated: Int, val unchanged: Int, val skipped: Int)
data class SurgeryImportIssueResponse(val row: Int, val message: String)
/** Linhas válidas da planilha por setor (antes do filtro), para a tela oferecer a escolha. */
data class SurgeryImportSectorResponse(val sector: String, val label: String, val rows: Int)
