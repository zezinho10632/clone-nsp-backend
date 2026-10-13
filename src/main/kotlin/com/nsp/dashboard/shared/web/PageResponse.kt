package com.nsp.dashboard.shared.web

import com.fasterxml.jackson.annotation.JsonPropertyOrder
import org.springframework.data.domain.Page

/**
 * Página no formato observado no serviço analisado (estilo Spring Data):
 *
 * ```json
 * { "content": [...], "page": 0, "size": 20, "totalElements": 4,
 *   "totalPages": 1, "first": true, "last": true }
 * ```
 */
@JsonPropertyOrder("content", "page", "size", "totalElements", "totalPages", "first", "last")
data class PageResponse<T>(
    val content: List<T>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
    val first: Boolean,
    val last: Boolean,
) {
    companion object {
        fun <S : Any, T> from(page: Page<S>, map: (S) -> T): PageResponse<T> = PageResponse(
            content = page.content.map(map),
            page = page.number,
            size = page.size,
            totalElements = page.totalElements,
            totalPages = page.totalPages,
            first = page.isFirst,
            last = page.isLast,
        )
    }
}
