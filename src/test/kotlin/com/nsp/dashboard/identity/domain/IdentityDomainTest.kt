package com.nsp.dashboard.identity.domain

import com.nsp.dashboard.identity.domain.policy.UserManagementPolicy
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.Locale
import java.util.UUID
import kotlin.test.*

class IdentityDomainTest {
    private val now = Instant.parse("2026-01-01T00:00:00Z")

    @Test fun `UserManagementPolicy somente ADMIN altera papel e estado`() {
        for (role in Role.entries) {
            assertEquals(role == Role.ADMIN, UserManagementPolicy.canChangeRole(role))
            assertEquals(role == Role.ADMIN, UserManagementPolicy.canChangeActive(role))
            for (target in Role.entries) {
                assertEquals(role == Role.ADMIN || target != Role.ADMIN, UserManagementPolicy.canManage(role, target))
            }
        }
    }

    @Test fun `EmailAddress D2 normaliza espacos e caixa independentemente do locale`() {
        val original = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))
            assertEquals("identity@exemplo.test", EmailAddress.normalize(" IDENTITY@EXEMPLO.TEST "))
            assertEquals("identity@exemplo.test", EmailAddress.normalize(EmailAddress.normalize("IDENTITY@EXEMPLO.TEST")))
        } finally { Locale.setDefault(original) }
    }

    @Test fun `User cria UUID normaliza email preserva autoria e audita mutacoes`() {
        val author = UUID.randomUUID()
        val user = User.create(" Nome ", " A@EXEMPLO.TEST ", "hash", Role.MANAGER, author, now)
        assertEquals(4, user.id.version())
        assertEquals("Nome", user.name)
        assertEquals("a@exemplo.test", user.email)
        assertEquals(author, user.createdBy)
        assertEquals(now, user.createdAt)
        assertEquals(now, user.updatedAt)
        assertTrue(user.active)
        assertNull(user.profileImageUrl)
        val later = now.plusSeconds(10)
        user.rename(" Outro ", later)
        assertEquals("Outro", user.name)
        assertEquals(later, user.updatedAt)
        user.changeRole(Role.ADMIN, later)
        assertEquals(Role.ADMIN, user.role)
        user.deactivate(later)
        assertFalse(user.active)
        user.changeActive(true, later)
        assertTrue(user.active)
        user.changePasswordHash("novo-hash", later)
        assertEquals("novo-hash", user.passwordHash)
        assertEquals(now, user.createdAt)
    }

    @Test fun `RefreshToken expira inclusive no limite e revogacao e idempotente`() {
        val token = RefreshToken(UUID.randomUUID(), UUID.randomUUID(), now.plusSeconds(10), createdAt = now)
        assertTrue(token.isUsableAt(now))
        assertFalse(token.isUsableAt(now.plusSeconds(10)))
        assertFalse(token.isUsableAt(now.plusSeconds(11)))
        token.revoke()
        token.revoke()
        assertFalse(token.isUsableAt(now))
    }
}
