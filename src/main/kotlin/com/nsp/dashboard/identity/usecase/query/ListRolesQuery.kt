package com.nsp.dashboard.identity.usecase.query

import com.nsp.dashboard.identity.domain.Role
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Component

/** Os papéis são um enum fechado; a listagem é paginada só para manter o contrato observado. */
@Component
class ListRolesQuery {
    fun execute(pageable: Pageable): Page<Role> {
        val all = Role.entries
        val content = all.drop(pageable.offset.coerceAtMost(all.size.toLong()).toInt()).take(pageable.pageSize)
        return PageImpl(content, pageable, all.size.toLong())
    }
}
