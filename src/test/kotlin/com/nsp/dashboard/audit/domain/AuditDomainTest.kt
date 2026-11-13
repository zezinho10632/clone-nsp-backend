package com.nsp.dashboard.audit.domain

import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.UUID
import kotlin.test.*

class AuditDomainTest {
    private fun entry(month: Int? = null, year: Int? = null, resource: String = "Sector", details: String = "Criou setor: Fictício") =
        AuditLog(UUID.randomUUID(), UUID.randomUUID(), "autor@exemplo.test", "Autor Fictício", month, year, null, AuditAction.INSERT, resource, details, Instant.EPOCH)

    @Test fun `competencia e opcional mas deve ser valida`() {
        entry(); entry(1, 2000); entry(12, 2100)
        for (month in listOf(0, 13)) assertFailsWith<IllegalArgumentException> { entry(month) }
        for (year in listOf(1999, 2101)) assertFailsWith<IllegalArgumentException> { entry(year = year) }
        assertFailsWith<IllegalArgumentException> { entry(resource = " ") }
        assertFailsWith<IllegalArgumentException> { entry(details = " ") }
    }
    @Test fun `emails do alvo sao redigidos somente em User`() {
        val details = "Atualizou usuário: Fictício (alvo+teste@exemplo.test) - e-mail antigo: antigo@exemplo.test"
        assertEquals("Atualizou usuário: Fictício ([email]) - e-mail antigo: [email]", AuditLog.redactUserDetails("User", details))
        assertEquals(details, AuditLog.redactUserDetails("Sector", details))
        assertEquals("Removeu usuário: Fictício ([email])", AuditLog.redactUserDetails("User", "Removeu usuário: Fictício ([email])"))
    }
    @Test fun `aceita acoes historicas raio x cirurgia parto e exportacao do monitoramento`() {
        assertEquals(setOf("CREATE", "INSERT", "UPDATE", "MODIFY", "DELETE", "REMOVE", "ADD_PERMISSION", "REMOVE_PERMISSION", "CLOSE", "REOPEN", "BATCH_CREATE", "INSERT_BATCH", "UPSERT_BATCH", "PASSWORD_CHANGE", "PROFILE_IMAGE_UPDATE", "LOG", "XRAY_RUN", "XRAY_READING", "XRAY_FINDING", "XRAY_REPORT", "SURGERY_CREATE", "SURGERY_UPDATE", "MONITORING_EXPORT", "BIRTH_CREATE", "BIRTH_UPDATE", "BIRTH_EXPORT", "SURGERY_EXPORT", "LAUNCH_EXPORT", "MONITORING_IMPORT", "SESSION_REVOKE"), AuditAction.entries.map { it.name }.toSet())
    }
}
