package com.nsp.dashboard.migration

import com.nsp.dashboard.migration.domain.*
import com.nsp.dashboard.migration.usecase.command.LoadMigrationUseCase
import com.nsp.dashboard.migration.usecase.port.MigrationSourcePort
import com.nsp.dashboard.organization.usecase.port.ImportOrganizationPort
import com.nsp.dashboard.identity.usecase.port.ImportIdentityPort
import com.nsp.dashboard.indicators.usecase.port.ImportIndicatorsPort
import com.nsp.dashboard.notifications.usecase.port.ImportNotificationsPort
import com.nsp.dashboard.audit.usecase.port.ImportAuditPort
import io.mockk.*
import org.junit.jupiter.api.Test
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.SimpleTransactionStatus
import java.nio.file.Path
import java.time.Clock
import java.util.UUID
import kotlin.test.*

class MigrationUseCaseTest {
    private val source = mockk<MigrationSourcePort>()
    private val organization = mockk<ImportOrganizationPort>()
    private val identity = mockk<ImportIdentityPort>(relaxed = true)
    private val indicators = mockk<ImportIndicatorsPort>()
    private val notifications = mockk<ImportNotificationsPort>()
    private val audit = mockk<ImportAuditPort>(relaxed = true)
    private val manager = mockk<PlatformTransactionManager>(relaxed = true)
    private val status = SimpleTransactionStatus()
    private val path = Path.of("ficticio")
    private fun execute(dry: Boolean): MigrationReport {
        every { manager.getTransaction(any()) } returns status
        return LoadMigrationUseCase(source, organization, identity, indicators, notifications, audit, manager, Clock.systemUTC()).execute(path, dry)
    }
    @Test fun `dry run marca rollback e concilia insercoes`() {
        every { source.read(path) } returns MigrationArchive(listOf(MigrationRow("sectors", mapOf("id" to UUID.randomUUID()), "fictício")), emptyList(), emptyMap(), emptyMap(), emptySet())
        every { organization.importRecord(any(), any()) } returns true
        val result = execute(true)
        assertTrue(status.isRollbackOnly); assertFalse(result.committed)
        assertEquals(1, result.tables["sectors"]!!.inserted)
        verify(exactly = 1) { identity.verifyPermissions(any(), any()) }
    }
    @Test fun `conflito aborta e nao escreve contextos seguintes`() {
        every { source.read(path) } returns MigrationArchive(listOf(MigrationRow("sectors", mapOf("id" to UUID.randomUUID()), "fictício")), emptyList(), emptyMap(), emptyMap(), emptySet())
        every { organization.importRecord(any(), any()) } throws IllegalStateException("Conflito de conteúdo")
        val result = execute(false)
        assertTrue(status.isRollbackOnly); assertFalse(result.committed)
        assertContains(result.divergences.single(), "Conflito")
        verify(exactly = 0) { audit.importRecord(any(), any()) }
    }
    @Test fun `registro identico e conciliado sem nova auditoria`() {
        every { source.read(path) } returns MigrationArchive(listOf(MigrationRow("sectors", mapOf("id" to UUID.randomUUID()), "fictício")), emptyList(), emptyMap(), emptyMap(), emptySet())
        every { organization.importRecord(any(), any()) } returns false
        val result = execute(false)
        assertTrue(result.committed)
        assertEquals(1, result.tables["sectors"]!!.existing)
        assertEquals(0, result.tables["sectors"]!!.inserted)
        verify(exactly = 0) { audit.importRecord(any(), any()) }
    }
    @Test fun `falha de leitura gera relatorio e rollback`() {
        every { source.read(path) } throws IllegalArgumentException("Arquivo ausente")
        assertEquals(listOf("Arquivo ausente"), execute(false).divergences)
        assertTrue(status.isRollbackOnly)
        verify(exactly = 0) { organization.importRecord(any(), any()) }
    }
}
