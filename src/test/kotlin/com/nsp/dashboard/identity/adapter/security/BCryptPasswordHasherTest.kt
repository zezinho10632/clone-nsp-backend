package com.nsp.dashboard.identity.adapter.security

import org.junit.jupiter.api.Test
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import kotlin.test.*

class BCryptPasswordHasherTest {
    private val hasher = BCryptPasswordHasher()

    @Test fun `preserva compatibilidade com BCrypt existente`() {
        val raw = "senha-ficticia"
        val legacy = BCryptPasswordEncoder().encode(raw)!!
        assertTrue(hasher.matches(raw, legacy))
        assertFalse(hasher.matches("incorreta", legacy))
        assertTrue(BCryptPasswordEncoder().matches(raw, hasher.hash(raw)))
    }

    @Test fun `contrato 128 caracteres nao trunca senha nem falha com Unicode`() {
        for (raw in listOf("a".repeat(128), "á".repeat(128))) {
            val hash = hasher.hash(raw)
            assertTrue(hash.length <= 100)
            assertTrue(hasher.matches(raw, hash))
            assertFalse(hasher.matches(raw.dropLast(1) + "b", hash))
            assertFalse(hasher.matches(raw.take(72), hash))
        }
    }

    @Test fun `login longo nao autentica pelo prefixo de senha curta`() {
        val short = "a".repeat(72)
        assertFalse(hasher.matches(short + "b", hasher.hash(short)))
    }
}
