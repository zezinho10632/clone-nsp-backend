package com.nsp.dashboard.surgery.usecase.port

interface ImportSurgeryPort {
    /** Upsert by historical string ID. True means first insertion; false means existing row reconciled. */
    fun importRecord(values: Map<String,Any?>): Boolean
}
