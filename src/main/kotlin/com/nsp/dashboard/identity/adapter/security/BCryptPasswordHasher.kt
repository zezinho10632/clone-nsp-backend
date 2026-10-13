package com.nsp.dashboard.identity.adapter.security

import com.nsp.dashboard.identity.usecase.port.PasswordHasherPort
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.stereotype.Component
import java.security.MessageDigest
import java.util.Base64

@Component
class BCryptPasswordHasher : PasswordHasherPort {
    private val encoder = BCryptPasswordEncoder()

    override fun hash(rawPassword: String): String =
        if (rawPassword.toByteArray(Charsets.UTF_8).size > BCRYPT_MAX_BYTES) {
            // BCrypt limita a entrada a 72 bytes; o contrato admite 128 caracteres.
            // O prefixo distingue o pré-hash dos hashes BCrypt já existentes.
            PREHASH_PREFIX + encoder.encode(prehash(rawPassword))!!
        } else {
            encoder.encode(rawPassword)!!
        }

    override fun matches(rawPassword: String, hash: String): Boolean =
        if (hash.startsWith(PREHASH_PREFIX)) {
            encoder.matches(prehash(rawPassword), hash.removePrefix(PREHASH_PREFIX))
        } else if (rawPassword.toByteArray(Charsets.UTF_8).size > BCRYPT_MAX_BYTES) {
            false
        } else {
            encoder.matches(rawPassword, hash)
        }

    private fun prehash(rawPassword: String): String = Base64.getEncoder().encodeToString(
        MessageDigest.getInstance("SHA-256").digest(rawPassword.toByteArray(Charsets.UTF_8)),
    )

    private companion object {
        const val BCRYPT_MAX_BYTES = 72
        const val PREHASH_PREFIX = "{bcrypt-sha256}"
    }
}
