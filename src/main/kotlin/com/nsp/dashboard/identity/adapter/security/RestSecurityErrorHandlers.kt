package com.nsp.dashboard.identity.adapter.security

import com.nsp.dashboard.shared.web.ApiErrors
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.core.AuthenticationException
import org.springframework.security.web.AuthenticationEntryPoint
import org.springframework.security.web.access.AccessDeniedHandler
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper

/**
 * Respostas da cadeia de segurança no envelope de erro da API — estas recusas
 * acontecem antes de qualquer controller, fora do alcance do
 * `GlobalExceptionHandler`.
 */
@Component
class RestSecurityErrorHandlers(
    private val objectMapper: ObjectMapper,
) : AuthenticationEntryPoint, AccessDeniedHandler {

    /** Sem token, token inválido ou expirado, ou usuário desativado: `401 UNAUTHORIZED`. */
    override fun commence(
        request: HttpServletRequest,
        response: HttpServletResponse,
        authException: AuthenticationException,
    ) = write(request, response, HttpStatus.UNAUTHORIZED, ApiErrors.UNAUTHORIZED, ApiErrors.UNAUTHORIZED_MESSAGE)

    override fun handle(
        request: HttpServletRequest,
        response: HttpServletResponse,
        accessDeniedException: AccessDeniedException,
    ) = write(
        request, response, HttpStatus.FORBIDDEN, ApiErrors.ACCESS_DENIED, ApiErrors.accessDeniedMessage(request.method),
    )

    private fun write(
        request: HttpServletRequest,
        response: HttpServletResponse,
        status: HttpStatus,
        code: String,
        message: String,
    ) {
        response.status = status.value()
        response.contentType = MediaType.APPLICATION_JSON_VALUE
        response.characterEncoding = Charsets.UTF_8.name()
        objectMapper.writeValue(response.outputStream, ApiErrors.body(code, message, null, request))
    }
}
