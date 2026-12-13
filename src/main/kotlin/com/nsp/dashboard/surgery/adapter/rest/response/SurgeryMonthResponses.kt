package com.nsp.dashboard.surgery.adapter.rest.response

import java.util.UUID

/** Contagem pela regra da Central. `sector` nulo = mês inteiro (todos os setores). `confirm` = o texto que o DELETE exige. */
data class SurgeryMonthDeleteCheckResponse(val competence: String, val sector: String?, val sectorLabel: String?, val total: Int, val fromSheet: Int,
    val fromScreen: Int, val complete: Int, val inProgress: Int, val hh: Int, val cc: Int, val confirm: String)
data class SurgeryMonthDeleteResponse(val competence: String, val sector: String?, val sectorLabel: String?, val deleted: Int, val fromSheet: Int,
    val fromScreen: Int, val backupId: UUID?)
/** Checklist apagado um a um; `backupId` = cópia guardada em `surgery_month_deletions`. */
data class SurgeryChecklistDeleteResponse(val id: String, val competence: String, val sector: String?, val sectorLabel: String?, val backupId: UUID)
