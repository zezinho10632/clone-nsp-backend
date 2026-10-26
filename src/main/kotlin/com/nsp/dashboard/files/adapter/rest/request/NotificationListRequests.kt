package com.nsp.dashboard.files.adapter.rest.request

/** Escolhas da ficha, enviadas como JSON no campo `choices`: nome na planilha → id do cadastro ou "skip". */
data class NotificationListChoicesRequest(
    val year: Int? = null, val units: Map<String, String>? = null, val categories: Map<String, String>? = null,
    val classifications: Map<String, String>? = null, val descriptions: Boolean? = null,
)
