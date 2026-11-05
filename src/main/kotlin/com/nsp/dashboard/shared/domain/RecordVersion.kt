package com.nsp.dashboard.shared.domain

import java.time.Instant

/**
 * Confere a versão que o aparelho tinha do registro (`baseUpdatedAt`) com a atual.
 * Sem base, não confere (comportamento anterior). Base diferente: 409 `RECORD_CHANGED`.
 */
object RecordVersion {
    fun requireBase(base: Instant?, current: Instant) {
        if (base != null && base != current) throw ConflictException("O registro foi alterado depois da cópia deste aparelho", "RECORD_CHANGED")
    }
}
