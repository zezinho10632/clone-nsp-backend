package com.nsp.dashboard.notifications.usecase.port

/** Historical INSERT-only boundary, preserving IDs, nullable dates and authors. */
interface ImportNotificationsPort {
    /** Returns true for an INSERT; false only for an identical existing record. */
    fun importRecord(table: String, values: Map<String, Any?>): Boolean
}
