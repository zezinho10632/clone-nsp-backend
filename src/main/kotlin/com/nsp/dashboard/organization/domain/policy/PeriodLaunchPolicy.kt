package com.nsp.dashboard.organization.domain.policy

import com.nsp.dashboard.organization.domain.PeriodStatus
import com.nsp.dashboard.shared.domain.ConflictException

object PeriodLaunchPolicy {
    /** não observado: plano §11.3 impede lançamentos em competência fechada. */
    fun requireOpen(status: PeriodStatus) {
        if (status == PeriodStatus.CLOSED) throw ConflictException("Período fechado não aceita lançamento", "PERIOD_CLOSED")
    }
}
