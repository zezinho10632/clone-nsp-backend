package com.nsp.dashboard.birth.usecase.port

interface ImportBirthPort {
    /** Upsert by historical string ID. True means first insertion; false means existing row reconciled. */
    fun importRecord(values: Map<String,Any?>): Boolean
}
