package com.nsp.dashboard.identity.adapter.rest

import com.nsp.dashboard.identity.adapter.rest.request.*
import com.nsp.dashboard.identity.domain.Role
import jakarta.validation.Validation
import org.junit.jupiter.api.Test
import kotlin.test.*

class IdentityRequestValidationTest {
    @Test fun `D3 nome email senha seguem contrato unico com mensagens por campo`() {
        Validation.buildDefaultValidatorFactory().use { factory ->
            val validator = factory.validator
            fun create(name: String = "Nome", email: String = "a@exemplo.test", password: String = "12345678") =
                CreateUserRequest(name, email, password, Role.MANAGER)
            val invalid = listOf(
                create(name = ""), create(name = "   "), create(name = "x".repeat(121)),
                create(email = "a@b"), create(email = "a@@exemplo.test"), create(email = "a".repeat(310) + "@exemplo.test"),
                create(password = "1234567"), create(password = "x".repeat(129)),
            )
            for (request in invalid) {
                val violations = validator.validate(request)
                assertTrue(violations.isNotEmpty())
                assertEquals(1, violations.map { it.propertyPath.toString() }.distinct().size)
                assertEquals(1, violations.map { it.message }.distinct().size)
            }
            for (size in listOf(8, 128)) {
                assertTrue(validator.validate(create(name = "n".repeat(120), password = "á".repeat(size))).isEmpty())
                assertTrue(validator.validate(ChangePasswordRequest("x".repeat(size))).isEmpty())
            }
            assertTrue(validator.validate(create(name = "n")).isEmpty())
            assertTrue(validator.validate(UpdateUserRequest()).isEmpty())
            assertTrue(validator.validate(UpdateUserRequest(name = " ")).isNotEmpty())
            for (size in listOf(7, 129)) {
                assertEquals(setOf("senha deve ter entre 8 e 128 caracteres"), validator.validate(ChangePasswordRequest("x".repeat(size))).map { it.message }.toSet())
            }
            // A senha de login pode ter qualquer tamanho: falha de credencial é 401.
            assertTrue(validator.validate(LoginRequest("a@exemplo.test", "x")).isEmpty())
            assertTrue(validator.validate(LoginRequest("a@b", "x")).isEmpty())
        }
    }
}
