package com.nsp.dashboard.birth.usecase.port

import com.nsp.dashboard.birth.domain.BirthColumnAlias

/** Colunas ensinadas da planilha do Parto Seguro (V36, tabela `birth_column_aliases`). */
interface BirthColumnAliasPort {
    fun list(): List<BirthColumnAlias>
    fun save(alias: BirthColumnAlias)
    fun delete(key: String): Boolean
}
