package com.nsp.dashboard.birth.usecase.port

import com.nsp.dashboard.birth.domain.BirthMonthDeletion

/** Apagar um mês: guarda a cópia dos registros (tabela `birth_month_deletions`) e apaga, na mesma transação. */
interface BirthMonthDeletionPort {
    fun archiveAndDelete(deletion: BirthMonthDeletion, checklistIds: List<String>): Int
}
