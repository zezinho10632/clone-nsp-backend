package com.nsp.dashboard.shared.domain

/**
 * Erro de regra de negócio. Não conhece HTTP: o código e o status HTTP são
 * traduzidos no tratamento global de exceções do `shared.web`.
 */
open class DomainException(
    val code: String,
    override val message: String,
    val details: Any? = null,
) : RuntimeException(message)

/** Entrada inválida do ponto de vista do domínio (não do formato do protocolo). */
class ValidationException(
    val field: String,
    override val message: String,
    val expectedType: String? = null,
) : DomainException(
    code = "BAD_REQUEST",
    message = message,
    details = buildMap {
        put("field", field)
        if (expectedType != null) put("expectedType", expectedType)
    },
)

/**
 * Recurso ausente. No serviço analisado o `details` vem `null` e alguns
 * recursos têm código próprio (ex.: `PERIOD_NOT_FOUND`).
 */
class NotFoundException(
    val resource: String,
    val identifier: Any?,
    code: String = "NOT_FOUND",
    override val message: String = "Recurso não encontrado",
) : DomainException(code = code, message = message)

/**
 * Falha de autenticação. O código distingue os casos observados:
 * `INVALID_CREDENTIALS` (login), `TOKEN_INVALID` (refresh) e `UNAUTHORIZED`
 * (sem token / token inválido).
 */
class AuthenticationFailedException(
    code: String = "UNAUTHORIZED",
    override val message: String = "Não autenticado",
) : DomainException(code = code, message = message)

/**
 * Autenticado, mas sem autorização. [requiredPermission] é a permissão do
 * catálogo que faltou; fica `null` quando a recusa vem de uma regra de negócio
 * e não da falta de uma permissão. Serve a quem trata a exceção (log, teste):
 * a resposta segue o contrato observado, com `details: null`.
 */
class AccessDeniedException(
    val requiredPermission: String? = null,
    override val message: String = "Você não tem permissão para realizar esta ação.",
) : DomainException(
    code = "ACCESS_DENIED",
    message = message,
)

/** Conflito de estado (ex.: nome já cadastrado). Cada recurso informa o seu código. */
class ConflictException(
    override val message: String,
    code: String = "CONFLICT",
    details: Any? = null,
) : DomainException(code = code, message = message, details = details)
