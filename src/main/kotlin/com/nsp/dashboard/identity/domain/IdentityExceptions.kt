package com.nsp.dashboard.identity.domain

import com.nsp.dashboard.shared.domain.AuthenticationFailedException
import com.nsp.dashboard.shared.domain.ConflictException
import com.nsp.dashboard.shared.domain.NotFoundException
import java.util.UUID

/**
 * Erros do contexto, com os códigos observados no serviço analisado. Os
 * **códigos** são do contrato; os textos de `message` de login, refresh e
 * e-mail duplicado não foram registrados na análise e são nossos.
 */
object IdentityErrors {

    /** Login errado **ou** usuário inativo — a resposta não distingue os dois. */
    fun invalidCredentials() = AuthenticationFailedException(
        code = "INVALID_CREDENTIALS",
        message = "E-mail ou senha inválidos",
    )

    fun invalidRefreshToken() = AuthenticationFailedException(
        code = "TOKEN_INVALID",
        message = "Token inválido ou expirado",
    )

    fun userAlreadyExists() = ConflictException(
        code = "USER_ALREADY_EXISTS",
        message = "Já existe um usuário com este e-mail",
    )

    fun userNotFound(id: UUID) = NotFoundException(resource = "User", identifier = id)

    fun permissionNotFound(id: UUID) = NotFoundException(resource = "Permission", identifier = id)

    fun sessionNotFound(id: UUID) = NotFoundException(resource = "Session", identifier = id)
}
