package com.nsp.dashboard.surgery.usecase.port

import com.nsp.dashboard.surgery.domain.SurgeryMonthDeletion

/** Apagar um mês: guarda a cópia dos registros (tabela `surgery_month_deletions`) e apaga, na mesma transação. */
interface SurgeryMonthDeletionPort {
    /** Devolve quantos foram apagados (= quantos foram copiados). */
    fun archiveAndDelete(deletion: SurgeryMonthDeletion, checklistIds: List<String>): Int
}
