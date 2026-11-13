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

    @Test fun `RefreshToken expira inclusive no limite e a troca o consome guardando a hora`() {
        val token = RefreshToken(UUID.randomUUID(), UUID.randomUUID(), now.plusSeconds(10), createdAt = now)
        assertTrue(token.isUsableAt(now))
        assertFalse(token.isUsableAt(now.plusSeconds(10)))
        assertFalse(token.isUsableAt(now.plusSeconds(11)))
        assertNull(token.rotatedAt)
        token.rotate(now.plusSeconds(3))
        assertFalse(token.isUsableAt(now))
        assertEquals(now.plusSeconds(3), token.rotatedAt)
    }

    @Test fun `RefreshReusePolicy so acusa reuso de refresh trocado ha mais que a tolerancia`() {
        val policy = RefreshReusePolicy(java.time.Duration.ofSeconds(30))
        fun token() = RefreshToken(UUID.randomUUID(), UUID.randomUUID(), now.plusSeconds(600), createdAt = now)
        val rotated = token().apply { rotate(now) }
        // Dentro da tolerância (inclusive no limite) é repetição inocente: duas abas, rede repetindo o pedido.
        assertFalse(policy.isReuse(rotated, now))
        assertFalse(policy.isReuse(rotated, now.plusSeconds(30)))
        assertTrue(policy.isReuse(rotated, now.plusSeconds(31)))
        // Nunca trocado: em vigor, vencido, ou invalidado junto com a sessão (sem hora de troca).
        assertFalse(policy.isReuse(token(), now.plusSeconds(3600)))
        assertFalse(policy.isReuse(token().apply { revoked = true }, now.plusSeconds(3600)))
        // Tolerância zero: qualquer reapresentação posterior conta.
        assertTrue(RefreshReusePolicy(java.time.Duration.ZERO).isReuse(rotated, now.plusMillis(1)))
        assertFailsWith<IllegalArgumentException> { RefreshReusePolicy(java.time.Duration.ofSeconds(-1)) }
    }

    private val device = ClientDevice("aparelho-ficticio-1", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36", "203.0.113.7")
    private fun session() = UserSession.open(UUID.randomUUID(), UUID.randomUUID(), device, now, now.plusSeconds(60), now.plusSeconds(600))

    @Test fun `UserSession vale ate ficar parada ou chegar ao teto o que vier primeiro`() {
        val session = session()
        assertEquals(now.plusSeconds(60), session.expiresAt)
        assertTrue(session.isActiveAt(now.plusSeconds(59)))
        assertFalse(session.isActiveAt(now.plusSeconds(60)))
        // Renovar empurra a validade, mas nunca além do teto.
        session.renew(now.plusSeconds(50), ClientDevice.UNKNOWN, now.plusSeconds(9999))
        assertEquals(now.plusSeconds(50), session.lastSeenAt)
        assertEquals(now.plusSeconds(600), session.expiresAt)
        assertTrue(session.isActiveAt(now.plusSeconds(599)))
        assertFalse(session.isActiveAt(now.plusSeconds(600)))
        assertEquals(now, session.createdAt)
    }

    @Test fun `UserSession renovacao atualiza o aparelho informado e nao apaga o que ja sabia`() {
        val session = session()
        session.renew(now, ClientDevice.UNKNOWN, now.plusSeconds(60))
        assertEquals(device.deviceId, session.deviceId); assertEquals(device.userAgent, session.userAgent); assertEquals(device.ip, session.ip)
        session.renew(now, ClientDevice(null, "Mozilla/5.0 (iPad; CPU OS 18_0 like Mac OS X) AppleWebKit/605.1.15 Version/18.0 Mobile/15E148 Safari/604.1", "198.51.100.9"), now.plusSeconds(60))
        assertEquals(device.deviceId, session.deviceId)
        assertEquals("Safari · iPad", session.deviceLabel); assertEquals("198.51.100.9", session.ip)
    }

    @Test fun `UserSession encerrada deixa de valer na hora e o primeiro encerramento fica registrado`() {
        val session = session()
        val admin = UUID.randomUUID()
        assertTrue(session.revoke(now.plusSeconds(1), admin, SessionRevokeReason.REVOKED_BY_ADMIN))
        assertFalse(session.isActiveAt(now.plusSeconds(1)))
        assertFalse(session.revoke(now.plusSeconds(5), null, SessionRevokeReason.SIGN_OUT))
        assertEquals(now.plusSeconds(1), session.revokedAt); assertEquals(admin, session.revokedBy)
        assertEquals(SessionRevokeReason.REVOKED_BY_ADMIN, session.revokeReason)
    }

    @Test fun `SessionLifetime conta o teto a partir do login e recusa duracao nao positiva`() {
        assertEquals(now.plus(java.time.Duration.ofDays(30)), SessionLifetime(java.time.Duration.ofDays(30)).absoluteExpiry(now))
        assertFailsWith<IllegalArgumentException> { SessionLifetime(java.time.Duration.ZERO) }
    }

    @Test fun `ClientDevice corta no tamanho da coluna e descarta id de aparelho fora do formato`() {
        val client = ClientDevice.of("  aparelho-ficticio-1 ", " " + "a".repeat(600), " 203.0.113.7 ")
        assertEquals("aparelho-ficticio-1", client.deviceId)
        assertEquals(ClientDevice.USER_AGENT_MAX, client.userAgent!!.length)
        assertEquals("203.0.113.7", client.ip)
        for (invalid in listOf("curto", "com espaço dentro", "x".repeat(65), "<script>alert(1)</script>", "")) assertNull(ClientDevice.of(invalid, null, null).deviceId)
        assertEquals(ClientDevice.UNKNOWN, ClientDevice.of(null, "   ", ""))
    }

    @Test fun `DeviceLabel le navegador e sistema dos User-Agent mais comuns`() {
        val cases = mapOf(
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36" to "Chrome · Windows",
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36 Edg/141.0.0.0" to "Edge · Windows",
            "Mozilla/5.0 (Linux; Android 14; SM-X210) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36" to "Chrome · tablet Android",
            "Mozilla/5.0 (Linux; Android 14; SM-A546B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0.0.0 Mobile Safari/537.36" to "Chrome · celular Android",
            "Mozilla/5.0 (Linux; Android 14; SAMSUNG SM-X210) AppleWebKit/537.36 (KHTML, like Gecko) SamsungBrowser/27.0 Chrome/125.0.0.0 Safari/537.36" to "Samsung Internet · tablet Android",
            "Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.0 Mobile/15E148 Safari/604.1" to "Safari · iPhone",
            "Mozilla/5.0 (iPad; CPU OS 18_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) CriOS/141.0.0.0 Mobile/15E148 Safari/604.1" to "Chrome · iPad",
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.0 Safari/605.1.15" to "Safari · Mac",
            "Mozilla/5.0 (X11; Linux x86_64; rv:140.0) Gecko/20100101 Firefox/140.0" to "Firefox · Linux",
            "python-requests/2.32.0" to "Programa (não é navegador)",
        )
        cases.forEach { (agent, label) -> assertEquals(label, DeviceLabel.of(agent), agent) }
        assertEquals(DeviceLabel.UNIDENTIFIED, DeviceLabel.of(null)); assertEquals(DeviceLabel.UNIDENTIFIED, DeviceLabel.of("  "))
    }
}
