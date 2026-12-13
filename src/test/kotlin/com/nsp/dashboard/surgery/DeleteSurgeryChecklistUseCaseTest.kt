package com.nsp.dashboard.surgery

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.authorization.AuthenticatedUser
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.shared.domain.AccessDeniedException
import com.nsp.dashboard.shared.domain.ConflictException
import com.nsp.dashboard.shared.domain.NotFoundException
import com.nsp.dashboard.surgery.domain.SurgeryChecklist
import com.nsp.dashboard.surgery.usecase.authorization.SurgeryAccessPolicy
import com.nsp.dashboard.surgery.usecase.command.DeleteSurgeryChecklistUseCase
import com.nsp.dashboard.surgery.usecase.port.SurgeryImportPeriodPort
import com.nsp.dashboard.surgery.usecase.port.SurgeryRepositoryPort
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.*

/** Apagar um checklist só (reusa SURGERY_MONTH_DELETE). Dados fictícios. */
class DeleteSurgeryChecklistUseCaseTest {
    private val admin = AuthenticatedUser(UUID.randomUUID(),"admin@exemplo.test","Admin Fictício",Role.ADMIN,setOf("SURGERY_MONTH_DELETE","SURGERY_CENTRAL_VIEW","SURGERY_CHECKLIST"))
    private var user = admin
    private val current = mockk<CurrentUserProvider> { every { require() } answers { user } }
    private val store = linkedMapOf<String,SurgeryChecklist>()
    private val repository = object: SurgeryRepositoryPort {
        override fun list() = store.values.toList()
        override fun get(id: String) = store[id]
        override fun save(checklist: SurgeryChecklist) { store[checklist.id] = checklist }
    }
    private val closedMonths = mutableSetOf<String>()
    private val periods = object: SurgeryImportPeriodPort { override fun closed(sector: String, competence: String, lock: Boolean) = competence in closedMonths }
    private val deletions = InMemorySurgeryMonthDeletions(store)
    private val audits = mutableListOf<RegisterAuditEntryInput>()
    private val audit = mockk<RegisterAuditEntryUseCase> { every { execute(capture(audits)) } returns mockk() }
    private val clock = object: Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId?) = this
        override fun instant(): Instant = Instant.parse("2026-12-04T12:00:00Z")
    }
    private val delete = DeleteSurgeryChecklistUseCase(repository,deletions,periods,SurgeryAccessPolicy(current),audit,clock)

    private fun seed() = listOf(SurgeryChecklist("H1","2026-10","sistema","HH",initials = "ABC",record = "9999"),SurgeryChecklist("H2","2026-10","planilha","HH"))
        .forEach { store[it.id] = it }

    @Test fun `apaga so o checklist pedido, guarda a copia e audita sem iniciais nem registro`() {
        seed()
        val done = delete.execute("H1")
        assertEquals(setOf("H2"),store.keys)
        assertEquals("H1",done.id)
        val (backup,rows) = deletions.copies.single()
        assertEquals(listOf("H1"),rows.map { it.id })
        assertEquals(listOf("2026-10","HH",admin.name,done.backupId),listOf(backup.competence,backup.sector,backup.deletedByName,backup.id))
        val entry = audits.single()
        assertEquals(AuditAction.DELETE,entry.action)
        assertEquals("Apagou o checklist H1 (2026-10, Hospital do Homem); cópia guardada ${backup.id}",entry.details)
        assertEquals("Hospital do Homem",entry.sectorName)
        assertTrue(listOf("ABC","9999").none { entry.details.contains(it) })
    }

    @Test fun `so quem tem a permissao de apagar mes apaga`() {
        seed()
        user = AuthenticatedUser(UUID.randomUUID(),"gestora@exemplo.test","Gestora Fictícia",Role.MANAGER,setOf("SURGERY_CENTRAL_VIEW","SURGERY_CHECKLIST"))
        assertFailsWith<AccessDeniedException> { delete.execute("H1") }
        user = AuthenticatedUser(UUID.randomUUID(),"colab@exemplo.test","Colaboradora Fictícia",Role.COLLABORATOR,setOf("SURGERY_CHECKLIST"))
        assertFailsWith<AccessDeniedException> { delete.execute("H1") }
        assertEquals(setOf("H1","H2"),store.keys)
        assertTrue(deletions.copies.isEmpty() && audits.isEmpty())
    }

    @Test fun `checklist inexistente e nao encontrado`() {
        seed()
        assertFailsWith<NotFoundException> { delete.execute("nao-existe") }
        assertEquals(2,store.size)
        assertTrue(audits.isEmpty())
    }

    @Test fun `mes fechado recusa e nada muda`() {
        seed()
        closedMonths += "2026-10"
        val error = assertFailsWith<ConflictException> { delete.execute("H1") }
        assertEquals("PERIOD_CLOSED",error.code)
        assertEquals(setOf("H1","H2"),store.keys)
        assertTrue(deletions.copies.isEmpty() && audits.isEmpty())
    }
}
