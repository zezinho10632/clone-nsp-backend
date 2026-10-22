package com.nsp.dashboard.surgery.adapter.rest.request

data class SaveSurgeryChecklistRequest(val sector: String? = null, val unit: String? = null, val procedureDate: String? = null,
    val admissionDate: String? = null, val collectionDate: String? = null, val initials: String? = null,
    val record: String? = null, val answers: Map<String, String?> = emptyMap())
