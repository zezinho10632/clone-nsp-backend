package com.nsp.dashboard.shared.web

import com.nsp.dashboard.shared.domain.AccessDeniedException
import com.nsp.dashboard.shared.domain.AuthenticationFailedException
import com.nsp.dashboard.shared.domain.ConflictException
import com.nsp.dashboard.shared.domain.DomainException
import com.nsp.dashboard.shared.domain.NotFoundException
import com.nsp.dashboard.shared.domain.ValidationException
import jakarta.servlet.http.HttpServletRequest
import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.HttpRequestMethodNotSupportedException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.MissingServletRequestParameterException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
import org.springframework.web.servlet.resource.NoResourceFoundException
import org.springframework.security.access.AccessDeniedException as SpringAccessDeniedException

/**
 * Traduz exceções para o envelope de erro observado no serviço analisado.
 *
 * Regra: o `domain` e o `usecase` nunca conhecem HTTP; o mapeamento de código
 * de negócio para status HTTP vive só aqui.
 */
@RestControllerAdvice
class GlobalExceptionHandler {

    private val log = LoggerFactory.getLogger(javaClass)

    @ExceptionHandler(ValidationException::class)
    fun handleValidation(ex: ValidationException, request: HttpServletRequest): ResponseEntity<ApiErrorResponse> =
        respond(HttpStatus.BAD_REQUEST, ex.code, ex.message, ex.details, request)

    @ExceptionHandler(NotFoundException::class)
    fun handleNotFound(ex: NotFoundException, request: HttpServletRequest): ResponseEntity<ApiErrorResponse> =
        respond(HttpStatus.NOT_FOUND, ex.code, ex.message, ex.details, request)

    @ExceptionHandler(AuthenticationFailedException::class)
    fun handleAuthentication(ex: AuthenticationFailedException, request: HttpServletRequest): ResponseEntity<ApiErrorResponse> =
        respond(HttpStatus.UNAUTHORIZED, ex.code, ex.message, ex.details, request)

    @ExceptionHandler(AccessDeniedException::class)
    fun handleAccessDenied(ex: AccessDeniedException, request: HttpServletRequest): ResponseEntity<ApiErrorResponse> =
        respond(HttpStatus.FORBIDDEN, ex.code, ex.message, ex.details, request)

    /**
     * Permissão ausente num endpoint anotado com [RequiresPermission].
     *
     * Contrato observado: `ACCESS_DENIED`, `details: null`, uma mensagem para
     * leitura e outra para ação. A permissão que faltou não vai na resposta.
     */
    @ExceptionHandler(SpringAccessDeniedException::class)
    fun handleMissingPermission(
        ex: SpringAccessDeniedException,
        request: HttpServletRequest,
    ): ResponseEntity<ApiErrorResponse> =
        respond(HttpStatus.FORBIDDEN, ApiErrors.ACCESS_DENIED, ApiErrors.accessDeniedMessage(request.method), null, request)

    @ExceptionHandler(ConflictException::class)
    fun handleConflict(ex: ConflictException, request: HttpServletRequest): ResponseEntity<ApiErrorResponse> =
        respond(HttpStatus.CONFLICT, ex.code, ex.message, ex.details, request)

    @ExceptionHandler(DomainException::class)
    fun handleDomain(ex: DomainException, request: HttpServletRequest): ResponseEntity<ApiErrorResponse> =
        respond(HttpStatus.UNPROCESSABLE_ENTITY, ex.code, ex.message, ex.details, request)

    /**
     * Valor fora da regra (Bean Validation) — forma observada:
     * `VALIDATION_ERROR` com `details.fields[{field, message}]`. A `message`
     * de topo é genérica; o motivo real fica em `details.fields`.
     */
    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleBeanValidation(
        ex: MethodArgumentNotValidException,
        request: HttpServletRequest,
    ): ResponseEntity<ApiErrorResponse> {
        val fields = ex.bindingResult.fieldErrors
            .map { mapOf("field" to it.field, "message" to (it.defaultMessage ?: "valor inválido")) }
            .distinctBy { it["field"] }
            .sortedBy { it["field"] }
        return respond(
            HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Erro de validação", mapOf("fields" to fields), request,
        )
    }

    /** Corpo ausente ou que não desserializa (campo obrigatório faltando, enum inválido) — `details: null`. */
    @ExceptionHandler(HttpMessageNotReadableException::class)
    fun handleUnreadableBody(
        ex: HttpMessageNotReadableException,
        request: HttpServletRequest,
    ): ResponseEntity<ApiErrorResponse> =
        respond(HttpStatus.BAD_REQUEST, "BAD_REQUEST", "Dados ausentes ou inválidos no corpo da requisição", null, request)

    /** Parâmetro de query obrigatório ausente — forma observada: `{parameter, expectedType}`. */
    @ExceptionHandler(MissingServletRequestParameterException::class)
    fun handleMissingParameter(
        ex: MissingServletRequestParameterException,
        request: HttpServletRequest,
    ): ResponseEntity<ApiErrorResponse> {
        val details = mapOf(
            "parameter" to ex.parameterName,
            "expectedType" to ex.parameterType.substringAfterLast('.').replaceFirstChar { it.uppercase() },
        )
        return respond(HttpStatus.BAD_REQUEST, "BAD_REQUEST", "Parâmetro obrigatório ausente", details, request)
    }

    /** Parâmetro de path/query que não converte para o tipo esperado (ex.: id que não é UUID). */
    @ExceptionHandler(MethodArgumentTypeMismatchException::class)
    fun handleTypeMismatch(
        ex: MethodArgumentTypeMismatchException,
        request: HttpServletRequest,
    ): ResponseEntity<ApiErrorResponse> {
        val details = mapOf(
            "parameter" to ex.name,
            "expectedType" to (ex.requiredType?.simpleName ?: "unknown"),
        )
        return respond(HttpStatus.BAD_REQUEST, "BAD_REQUEST", "Parâmetro inválido", details, request)
    }

    /** Método HTTP errado — forma observada: `{method, supportedMethods}`. */
    @ExceptionHandler(HttpRequestMethodNotSupportedException::class)
    fun handleMethodNotAllowed(
        ex: HttpRequestMethodNotSupportedException,
        request: HttpServletRequest,
    ): ResponseEntity<ApiErrorResponse> {
        val details = mapOf(
            "method" to ex.method,
            "supportedMethods" to (ex.supportedMethods?.toList() ?: emptyList<String>()),
        )
        return respond(HttpStatus.METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED", "Método HTTP não suportado", details, request)
    }

    @ExceptionHandler(NoResourceFoundException::class)
    fun handleNoResource(ex: NoResourceFoundException, request: HttpServletRequest): ResponseEntity<ApiErrorResponse> =
        respond(HttpStatus.NOT_FOUND, "NOT_FOUND", "Recurso não encontrado", null, request)

    /** Qualquer falha não prevista: não vaza detalhe interno ao cliente. */
    @ExceptionHandler(Exception::class)
    fun handleUnexpected(ex: Exception, request: HttpServletRequest): ResponseEntity<ApiErrorResponse> {
        log.error("Falha não prevista em {} {}", request.method, request.requestURI, ex)
        return respond(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "Erro interno do servidor", null, request)
    }

    private fun respond(
        status: HttpStatus,
        code: String,
        message: String,
        details: Any?,
        request: HttpServletRequest,
    ): ResponseEntity<ApiErrorResponse> =
        ResponseEntity.status(status).body(ApiErrors.body(code, message, details, request))
}
