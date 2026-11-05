package com.nsp.dashboard.notifications.usecase

import com.nsp.dashboard.notifications.domain.*
import com.nsp.dashboard.notifications.usecase.command.*
import com.nsp.dashboard.notifications.usecase.port.NotificationRepositoryPort
import com.nsp.dashboard.organization.usecase.port.*
import com.nsp.dashboard.organization.domain.PeriodStatus
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.authorization.*
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.shared.domain.*
import io.mockk.*
import org.junit.jupiter.api.Test
import java.time.*
import java.util.UUID
import kotlin.test.*

class NotificationsUseCaseTest {
    private val repository = mockk<NotificationRepositoryPort>(relaxed = true)
    private val organization = mockk<OrganizationLookupPort>()
    private val user = mockk<CurrentUserProvider>()
    private val audit = mockk<RegisterAuditEntryUseCase>(relaxed = true)
    private val now = Instant.parse("2030-01-01T00:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private val author = UUID.randomUUID()
    private val sector = SectorReference(UUID.randomUUID(), "Unidade Fictícia", true)
    private val period = PeriodReference(UUID.randomUUID(), sector, 1, 2030, PeriodStatus.OPEN, true)
    private val input = NotificationInput(sector.id, period.id, values = mapOf("totalQuantity" to 42))
    private val validate = ValidateNotificationLaunch(organization)
    private val text = NotificationAuditText(organization)
    private fun setup() {
        every { organization.resolvePeriodForLaunch(period.id) } returns period
        every { organization.resolveSector(sector.id) } returns sector
        every { user.require() } returns AuthenticatedUser(author, "ficticio@exemplo.test", "Fictício", Role.ADMIN, emptySet())
        every { repository.findByKey(any(), any()) } returns null
        every { repository.insert(any(), any()) } returns true
        every { repository.update(any(), any()) } returns true
    }
    private fun create() = CreateNotificationUseCase(repository, validate, user, clock, audit, text, organization)
    private fun batch() = UpsertNotificationBatchUseCase(repository, validate, organization, user, clock, audit)
    @Test fun `individual cria autor e auditoria observada`() {
        setup(); val r = create().execute(NotificationKind.TOTAL, input)
        assertEquals(author, r.createdBy)
        verify { repository.insert(NotificationKind.TOTAL, r) }
        verify { audit.execute(match { it.details == "Registrou total de notificações: 42" && it.periodMonth == 1 && it.periodYear == 2030 }) }
    }
    @Test fun `individual repetido nao atualiza nem audita`() {
        setup(); val old = NotificationRecords.create(NotificationKind.TOTAL, period.id, sector.id, null, input.values, author, now)
        every { repository.findByKey(any(), any()) } returns old
        assertEquals(old, assertFailsWith<DuplicateNotificationException> { create().execute(NotificationKind.TOTAL, input) }.conflictingResource)
        verify(exactly = 0) { repository.insert(any(), any()); repository.update(any(), any()); audit.execute(any()) }
    }
    @Test fun `validacao precede busca e periodo fechado bloqueia`() {
        setup()
        assertFailsWith<NotificationValidationException> { create().execute(NotificationKind.TOTAL, input.copy(values = mapOf("totalQuantity" to -1))) }
        verify(exactly = 0) { organization.resolvePeriodForLaunch(any()) }
        every { organization.resolvePeriodForLaunch(period.id) } returns period.copy(status = PeriodStatus.CLOSED)
        assertFailsWith<ConflictException> { create().execute(NotificationKind.TOTAL, input) }
        verify(exactly = 0) { repository.insert(any(), any()) }
    }
    @Test fun `lote preserva id autor e criacao na sobrescrita e retorna entidade`() {
        setup(); val old = NotificationRecords.create(NotificationKind.TOTAL, period.id, sector.id, null, input.values, author, now.minusSeconds(60))
        every { repository.findByKey(any(), any()) } returns old
        val result = batch().execute(NotificationKind.TOTAL, listOf(input.copy(values = mapOf("totalQuantity" to 9))))
        assertEquals(1, result.updated); assertEquals(old.id, result.items.single().data.id)
        assertEquals(old.createdAt, result.items.single().data.createdAt); assertEquals(author, result.items.single().data.createdBy)
        verify { repository.update(NotificationKind.TOTAL, match { it.values()["totalQuantity"] == 9 }) }
    }
    @Test fun `lote repetido usa primeira ocorrencia e DUPLICATE`() {
        setup(); val captured = slot<NotificationRecord>()
        every { repository.insert(any(), capture(captured)) } returns true
        every { repository.findByKey(any(), any()) } answers { if(captured.isCaptured) captured.captured else null }
        val result = batch().execute(NotificationKind.TOTAL, listOf(input, input.copy(values = mapOf("totalQuantity" to 99))))
        assertEquals(1, result.created); assertEquals(1, result.duplicates)
        assertEquals(NotificationItemStatus.DUPLICATE, result.items[1].status)
        assertEquals(42, result.items[1].data.values()["totalQuantity"])
    }
    @Test fun `lote valida todas as referencias antes de escrever`() {
        setup(); val missing = UUID.randomUUID()
        every { organization.resolvePeriodForLaunch(missing) } throws NotFoundException("Period", missing, "PERIOD_NOT_FOUND")
        assertFailsWith<NotFoundException> { batch().execute(NotificationKind.TOTAL, listOf(input, input.copy(periodId = missing))) }
        verify(exactly = 0) { repository.insert(any(), any()); repository.update(any(), any()); audit.execute(any()) }
    }
    @Test fun `growth nao resolve periodo e trava setor`() {
        setup(); val r = create().execute(NotificationKind.GROWTH, NotificationInput(sector.id, year = 2030, values = mapOf("growthPercentage" to -8.75)))
        assertNull(r.periodId); verify { repository.lockSector(sector.id) }
        verify(exactly = 0) { organization.resolvePeriodForLaunch(any()) }
    }
    @Test fun `patch com base antiga da 409 RECORD_CHANGED sem escrever e base igual ou ausente passa`() {
        setup(); val old = NotificationRecords.create(NotificationKind.TOTAL, period.id, sector.id, null, input.values, author, now.minusSeconds(60))
        every { repository.findById(NotificationKind.TOTAL, old.id) } returns old
        val useCase = UpdateNotificationUseCase(repository, validate, organization, clock, audit, text)
        val error = assertFailsWith<ConflictException> { useCase.execute(NotificationKind.TOTAL, old.id, mapOf("totalQuantity" to 7), old.updatedAt!!.minusSeconds(60)) }
        assertEquals("RECORD_CHANGED", error.code)
        verify(exactly = 0) { repository.update(any(), any()); audit.execute(any()) }
        useCase.execute(NotificationKind.TOTAL, old.id, mapOf("totalQuantity" to 7), old.updatedAt)
        useCase.execute(NotificationKind.TOTAL, old.id, mapOf("totalQuantity" to 8))
        verify(exactly = 2) { repository.update(NotificationKind.TOTAL, any()) }
    }
    @Test fun `patch conflito de chave nao escreve e delete ausente nao audita`() {
        setup(); val a = NotificationRecords.create(NotificationKind.DESCRIPTION, period.id, sector.id, null, mapOf("description" to "Evento A", "descriptionQuantity" to 1), author, now)
        val b = NotificationRecords.create(NotificationKind.DESCRIPTION, period.id, sector.id, null, mapOf("description" to "Evento B", "descriptionQuantity" to 2), author, now)
        every { repository.findById(NotificationKind.DESCRIPTION, a.id) } returns a
        every { repository.findByKey(NotificationKind.DESCRIPTION, any()) } returns b
        assertFailsWith<DuplicateNotificationException> { UpdateNotificationUseCase(repository, validate, organization, clock, audit, text).execute(NotificationKind.DESCRIPTION, a.id, mapOf("description" to "Evento B")) }
        every { repository.findById(any(), any()) } returns null
        assertFailsWith<NotFoundException> { DeleteNotificationUseCase(repository, validate, audit, text).execute(NotificationKind.DESCRIPTION, UUID.randomUUID()) }
        verify(exactly = 0) { repository.update(any(), any()); repository.delete(any(), any()); audit.execute(any()) }
    }
    private fun description(name: String, qty: Int, periodId: UUID = period.id) =
        NotificationRecords.create(NotificationKind.DESCRIPTION, periodId, sector.id, null, mapOf("description" to name, "descriptionQuantity" to qty), author, now.minusSeconds(60)) as NotificationByDescription
    @Test fun `lote substitui a descricao do mes escrita com outra grafia em vez de duplicar`() {
        setup(); val old = description("FALHA NA ASSISTENCIA DE ENFERMAGEM", 1)
        every { repository.findByPeriods(NotificationKind.DESCRIPTION, listOf(period.id)) } returns listOf(old)
        val result = batch().execute(NotificationKind.DESCRIPTION, listOf(NotificationInput(sector.id, period.id, values = mapOf("description" to "FALHAS NA ASSISTÊNCIA DE ENFERMAGEM", "descriptionQuantity" to 1))))
        assertEquals(0, result.created); assertEquals(1, result.updated)
        verify { repository.update(NotificationKind.DESCRIPTION, match { it.id == old.id && it.values()["description"] == "FALHAS NA ASSISTÊNCIA DE ENFERMAGEM" }) }
        verify(exactly = 0) { repository.insert(any(), any()) }
    }
    @Test fun `unificar renomeia e soma as grafias do mesmo mes e audita`() {
        setup(); val other = UUID.randomUUID()
        val a = description("FALHA NA DOCUMENTAÇÃO CLÍNICA", 41); val b = description("FALHAS NA DOCUMENTAÇÃO CLINICAS", 4); val c = description("Falha na documentacao clinica", 2, other)
        every { repository.findAll(NotificationKind.DESCRIPTION) } returns listOf(a, b, c, description("IPCS", 3))
        val r = UnifyDescriptionsUseCase(repository, clock, audit).execute(" FALHA NA DOCUMENTAÇÃO CLÍNICA ")
        assertEquals(1, r.renamed); assertEquals(1, r.merged)
        verify { repository.delete(NotificationKind.DESCRIPTION, b.id) }
        verify { repository.update(NotificationKind.DESCRIPTION, match { it.id == a.id && it.values()["descriptionQuantity"] == 45 }) }
        verify { repository.update(NotificationKind.DESCRIPTION, match { it.id == c.id && it.values()["description"] == "FALHA NA DOCUMENTAÇÃO CLÍNICA" && it.values()["descriptionQuantity"] == 2 }) }
        verify { audit.execute(match { it.details.startsWith("Unificou as grafias da descrição \"FALHA NA DOCUMENTAÇÃO CLÍNICA\"") }) }
    }
}
