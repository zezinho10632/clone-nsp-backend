package com.nsp.dashboard.shared.web

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter
import java.util.UUID

/**
 * Garante um `requestId` por requisição e o devolve no cabeçalho
 * `X-Request-Id`, para correlação com o envelope de erro.
 *
 * O serviço analisado devolve um UUID no corpo do erro; adotamos o mesmo
 * formato e o aceitamos de entrada quando o cliente já envia um.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class RequestIdFilter : OncePerRequestFilter() {

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        val requestId = request.getHeader(REQUEST_ID_HEADER)
            ?.takeIf { it.isNotBlank() }
            ?: UUID.randomUUID().toString()

        request.setAttribute(REQUEST_ID_ATTRIBUTE, requestId)
        response.setHeader(REQUEST_ID_HEADER, requestId)
        filterChain.doFilter(request, response)
    }

    companion object {
        const val REQUEST_ID_HEADER = "X-Request-Id"
        const val REQUEST_ID_ATTRIBUTE = "nsp.requestId"

        fun requestIdOf(request: HttpServletRequest): String =
            request.getAttribute(REQUEST_ID_ATTRIBUTE) as? String ?: UUID.randomUUID().toString()
    }
}
