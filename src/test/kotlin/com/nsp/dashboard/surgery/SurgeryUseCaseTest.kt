package com.nsp.dashboard.surgery

import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.authorization.AuthenticatedUser
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.shared.domain.AccessDeniedException
import com.nsp.dashboard.shared.domain.NotFoundException
import com.nsp.dashboard.surgery.domain.*
import com.nsp.dashboard.surgery.usecase.authorization.SurgeryAccessPolicy
import com.nsp.dashboard.surgery.usecase.command.SaveSurgeryChecklistUseCase
import com.nsp.dashboard.surgery.usecase.port.SurgeryRepositoryPort
import com.nsp.dashboard.surgery.usecase.query.*
import io.mockk.*
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.*

class SurgeryUseCaseTest {
    private val owner = AuthenticatedUser(UUID.randomUUID(),"ficticia@exemplo.test","Pessoa Fictícia",Role.COLLABORATOR,setOf("SURGERY_CHECKLIST"))
    private val current = mockk<CurrentUserProvider>()
    private val access = SurgeryAccessPolicy(current)
    private val repository = mockk<SurgeryRepositoryPort>()
    @Test fun `lista filtra autor periodo setor e ordena por procedimento e id descendentes`() {
        every { current.require() } returns owner
        val a = SurgeryChecklist("A","2026-01","sistema","HH",procedureDate = "2026-01-01",userId = owner.id)
        val b = a.copy(id = "B")
        val c = a.copy(id = "C",procedureDate = "2026-01-02")
        every { repository.list() } returns listOf(a,b,c,a.copy(id = "ALHEIO",userId = UUID.randomUUID()),a.copy(id = "CC",sector = "CC"),a.copy(id = "OUTRO-MES",competence = "2026-02"))
        assertEquals(listOf("C","B","A"),ListSurgeryChecklistsQuery(repository,access).execute(SurgeryFilter("2026-01","2026-01","HH")).map { it.id })
    }
    @Test fun `central depende da permissao efetiva e nao do papel`() {
        every { current.require() } returns owner
        assertFailsWith<AccessDeniedException> { GetSurgeryStatsQuery(repository,access).execute() }
        verify(exactly = 0) { repository.list() }
        every { current.require() } returns owner.copy(permissions = owner.permissions + "SURGERY_CENTRAL_VIEW")
        every { repository.list() } returns emptyList()
        assertEquals(0,GetSurgeryStatsQuery(repository,access).execute().total)
    }
    @Test fun `leitura alheia retorna 404 e tentativa de alteracao nao grava nem audita`() {
        every { current.require() } returns owner
        val r = SurgeryChecklist("F1","2026-01","planilha",userId = UUID.randomUUID())
        every { repository.get("F1") } returns r
        assertFailsWith<NotFoundException> { GetSurgeryChecklistQuery(repository,access).execute("F1") }
        val audit = mockk<RegisterAuditEntryUseCase>()
        val save = SaveSurgeryChecklistUseCase(repository,access,audit,Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"),ZoneOffset.UTC))
        assertEquals("Só quem lançou ou o gestor altera este checklist",assertFailsWith<AccessDeniedException> { save.execute("F1",SurgeryInput("HH","1B","2026-01-02")) }.message)
        verify(exactly = 0) { repository.save(any()) }; verify { audit wasNot Called }
    }
    @Test fun `LGPD converte MARIA e preserva JSS ao reeditar sem mudar nome`() {
        every { current.require() } returns owner
        every { repository.save(any()) } just Runs
        val audit = mockk<RegisterAuditEntryUseCase>(relaxed = true)
        val save = SaveSurgeryChecklistUseCase(repository,access,audit,Clock.fixed(Instant.parse("2026-11-03T00:00:00Z"),ZoneOffset.UTC))
        val input = SurgeryInput("HH","1B","2026-11-03",initials = "MARIA")
        val first = save.execute(null,input)
        assertEquals("M",first.initials)
        val stored = first.copy(initials = "JSS")
        every { repository.get(stored.id) } returns stored
        assertEquals("JSS",save.execute(stored.id,input.copy(initials = "JSS",record = "234")).initials)
        assertEquals(owner.name,first.userName)
    }

}
