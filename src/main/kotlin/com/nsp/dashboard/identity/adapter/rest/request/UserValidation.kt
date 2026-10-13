package com.nsp.dashboard.identity.adapter.rest.request

/**
 * Contrato único de validação de usuário (decisão D3). O frontend deriva estas
 * regras do OpenAPI gerado — não existe uma segunda lista.
 *
 * Os textos seguem o padrão observado em `/sectors` ("nome deve ter entre 1 e
 * 120 caracteres"); os de usuário não foram registrados na análise.
 */
internal object UserValidation {
    const val NAME_MAX = 120
    const val NAME_MESSAGE = "nome deve ter entre 1 e 120 caracteres"

    /** Pelo menos um caractere que não seja espaço. */
    const val NOT_BLANK_PATTERN = "(?s).*\\S.*"

    const val EMAIL_MAX = 320
    const val EMAIL_MESSAGE = "deve ser um endereço de e-mail válido"

    /** O `@Email` aceita `a@b`; exigimos também um ponto no domínio. */
    const val EMAIL_PATTERN = "^\\s*[^@\\s]+@[^@\\s]+\\.[^@\\s]+\\s*$"

    const val PASSWORD_MIN = 8
    const val PASSWORD_MAX = 128
    const val PASSWORD_MESSAGE = "senha deve ter entre 8 e 128 caracteres"
}
