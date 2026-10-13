package com.nsp.dashboard.shared.web

import jakarta.servlet.http.HttpServletRequest
import java.time.Instant

/**
 * Monta o envelope de erro. Usado pelo tratamento global de exceções e pelos
 * pontos da cadeia de segurança que respondem antes de chegar a um controller.
 */
object ApiErrors {
    const val UNAUTHORIZED = "UNAUTHORIZED"
    const val UNAUTHORIZED_MESSAGE = "Não autenticado"
    const val ACCESS_DENIED = "ACCESS_DENIED"

    /** Mensagens observadas no 403: uma para leitura, outra para ação. */
    fun accessDeniedMessage(httpMethod: String): String =
        if (httpMethod.equals("GET", ignoreCase = true)) {
            "Você não tem permissão para acessar este recurso."
        } else {
            "Você não tem permissão para realizar esta ação."
        }

    fun body(code: String, message: String, details: Any?, request: HttpServletRequest): ApiErrorResponse =
        ApiErrorResponse(
            error = ApiError(
                code = code,
                message = message,
                details = details,
                requestId = RequestIdFilter.requestIdOf(request),
                timestamp = Instant.now().toString(),
            ),
        )
}
