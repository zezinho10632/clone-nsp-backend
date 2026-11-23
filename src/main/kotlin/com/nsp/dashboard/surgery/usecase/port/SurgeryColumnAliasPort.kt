package com.nsp.dashboard.surgery.usecase.port

import com.nsp.dashboard.surgery.domain.SurgeryColumnAlias

/** Colunas ensinadas da planilha da Cirurgia Segura (V36, tabela `surgery_column_aliases`). */
interface SurgeryColumnAliasPort {
    fun list(): List<SurgeryColumnAlias>
    fun save(alias: SurgeryColumnAlias)
    fun delete(key: String): Boolean
}
