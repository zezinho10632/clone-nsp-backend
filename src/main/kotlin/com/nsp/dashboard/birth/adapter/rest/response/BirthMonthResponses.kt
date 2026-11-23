package com.nsp.dashboard.birth.adapter.rest.response

import java.util.UUID

/** Contagem pela regra da Central (competência gravada; todas as origens). `confirm` = o texto que o DELETE exige. */
data class BirthMonthDeleteCheckResponse(val competence: String, val total: Int, val fromSheet: Int, val fromScreen: Int,
    val complete: Int, val partial: Int, val blank: Int, val confirm: String)
data class BirthMonthDeleteResponse(val competence: String, val deleted: Int, val fromSheet: Int, val fromScreen: Int, val backupId: UUID?)
