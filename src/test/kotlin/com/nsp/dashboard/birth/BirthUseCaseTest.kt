package com.nsp.dashboard.birth

import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.authorization.AuthenticatedUser
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.shared.domain.AccessDeniedException
import com.nsp.dashboard.shared.domain.NotFoundException
import com.nsp.dashboard.birth.domain.*
import com.nsp.dashboard.birth.usecase.authorization.BirthAccessPolicy
import com.nsp.dashboard.birth.usecase.command.SaveBirthChecklistUseCase
import com.nsp.dashboard.birth.usecase.port.BirthRepositoryPort
import com.nsp.dashboard.birth.usecase.query.*
import io.mockk.*
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.*

class BirthUseCaseTest {
    private val owner = AuthenticatedUser(UUID.randomUUID(),"ficticia@exemplo.test","Pessoa Fictícia",Role.COLLABORATOR,setOf("BIRTH_CHECKLIST"))
    private val current = mockk<CurrentUserProvider>()
    private val access = BirthAccessPolicy(current)
    private val repository = mockk<BirthRepositoryPort>()
    @Test fun `lista filtra autor periodo e ordena por parto e id descendentes`() {
        every { current.require() } returns owner
        val a = BirthChecklist("A","2026-01","sistema",birthDate = "2026-01-01",userId = owner.id)
        val b = a.copy(id = "B")
        val c = a.copy(id = "C",birthDate = "2026-01-02")
        val fallback = a.copy(id = "FALLBACK",birthDate = null)
        every { repository.list() } returns listOf(a,b,c,fallback,a.copy(id = "ALHEIO",userId = UUID.randomUUID()),a.copy(id = "OUTRO-MES",competence = "2026-02"))
        assertEquals(listOf("C","B","A","FALLBACK"),ListBirthChecklistsQuery(repository,access).execute(BirthFilter("2026-01","2026-01")).map { it.id })
    }
    @Test fun `seed nao sobrescreve checklists existentes`() {
        val saved = BirthDevelopmentFixtures.generate(owner.id,owner.name).first()
        every { repository.get(any()) } answers { if (firstArg<String>() == saved.id) saved else null }
        every { repository.save(any()) } just Runs
        com.nsp.dashboard.birth.usecase.command.SeedBirthChecklistsUseCase(repository).execute(owner.id,owner.name)
        verify(exactly = 23) { repository.save(any()) }
        verify(exactly = 0) { repository.save(match { it.id == saved.id }) }
    }
    @Test fun `central depende da permissao efetiva e nao do papel`() {
        every { current.require() } returns owner
        assertFailsWith<AccessDeniedException> { GetBirthStatsQuery(repository,access).execute() }
        verify(exactly = 0) { repository.list() }
        every { current.require() } returns owner.copy(permissions = owner.permissions + "BIRTH_CENTRAL_VIEW")
        every { repository.list() } returns emptyList()
        assertEquals(0,GetBirthStatsQuery(repository,access).execute().total)
    }
    @Test fun `leitura alheia retorna 404 e tentativa de alteracao nao grava nem audita`() {
        every { current.require() } returns owner
        val r = BirthChecklist("F1","2026-01","planilha",userId = UUID.randomUUID())
        every { repository.get("F1") } returns r
        assertFailsWith<NotFoundException> { GetBirthChecklistQuery(repository,access).execute("F1") }
        val audit = mockk<RegisterAuditEntryUseCase>()
        val save = SaveBirthChecklistUseCase(repository,access,audit,Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"),ZoneOffset.UTC))
        assertEquals("Só quem lançou ou o gestor altera este checklist",assertFailsWith<AccessDeniedException> { save.execute("F1",BirthInput("2026-01-02")) }.message)
        verify(exactly = 0) { repository.save(any()) }; verify { audit wasNot Called }
    }
    @Test fun `LGPD converte MARIA e preserva JSS ao reeditar sem mudar nome`() {
        every { current.require() } returns owner
        every { repository.save(any()) } just Runs
        val audit = mockk<RegisterAuditEntryUseCase>(relaxed = true)
        val save = SaveBirthChecklistUseCase(repository,access,audit,Clock.fixed(Instant.parse("2026-11-03T00:00:00Z"),ZoneOffset.UTC))
        val input = BirthInput("2026-11-03",initials = "MARIA")
        val first = save.execute(null,input)
        assertEquals("M",first.initials)
        val stored = first.copy(initials = "JSS")
        every { repository.get(stored.id) } returns stored
        assertEquals("JSS",save.execute(stored.id,input.copy(initials = "JSS",record = "234")).initials)
        assertEquals(owner.name,first.userName)
    }

}
