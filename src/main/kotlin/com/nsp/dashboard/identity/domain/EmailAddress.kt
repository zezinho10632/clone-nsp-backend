package com.nsp.dashboard.identity.domain

import java.util.Locale

/**
 * E-mail normalizado (decisão D2): sem espaços nas pontas e em minúsculas, no
 * armazenamento e na autenticação. No serviço analisado o login era
 * case-sensitive (`A@X.com` falhava onde `a@x.com` entrava).
 */
object EmailAddress {
    fun normalize(raw: String): String = raw.trim().lowercase(Locale.ROOT)
}
