package com.nsp.dashboard.shared.web

import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Pageable
import org.springframework.data.domain.Sort

/** Converte `?page&size` em [Pageable], tolerando valores fora da faixa em vez de falhar. */
object PageParams {
    const val DEFAULT_SIZE = 20
    const val MAX_SIZE = 200

    fun of(page: Int?, size: Int?, sort: Sort = Sort.unsorted()): Pageable =
        PageRequest.of((page ?: 0).coerceAtLeast(0), (size ?: DEFAULT_SIZE).coerceIn(1, MAX_SIZE), sort)
}
