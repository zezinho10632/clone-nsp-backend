package com.nsp.dashboard.reporting.adapter.rest.request

/** `validFrom` = primeira competência (AAAA-MM) em que a meta nova vale. */
data class SetDashboardGoalRequest(val value: Int, val validFrom: String)
