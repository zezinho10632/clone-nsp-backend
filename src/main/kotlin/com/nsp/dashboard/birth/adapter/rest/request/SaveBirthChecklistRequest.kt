package com.nsp.dashboard.birth.adapter.rest.request

data class SaveBirthChecklistRequest(val birthDate: String? = null, val collectionDate: String? = null,
    val initials: String? = null, val record: String? = null, val answers: Map<String,String?> = emptyMap(),
    val details: Map<String,Any?> = emptyMap(), val multi: Map<String,List<String>> = emptyMap(),
    val bloodLossMl: Any? = null, val bloodLossIc: Any? = null)
