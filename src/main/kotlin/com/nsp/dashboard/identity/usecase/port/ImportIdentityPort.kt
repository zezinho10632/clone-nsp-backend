package com.nsp.dashboard.identity.usecase.port

/** Historical INSERT-only boundary, preserving IDs, nullable dates and authors. */
interface ImportIdentityPort {
    fun verifyPermissions(permissions: List<Map<String, Any?>>, roles: Map<String, List<Map<String, Any?>>>)

    /** Returns true for an INSERT; false only for an identical existing record. */
    fun importRecord(table: String, values: Map<String, Any?>): Boolean
}
