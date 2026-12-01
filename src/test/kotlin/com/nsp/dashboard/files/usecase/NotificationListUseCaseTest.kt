package com.nsp.dashboard.files.usecase

import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.files.domain.*
import com.nsp.dashboard.files.usecase.command.ImportNotificationListUseCase
import com.nsp.dashboard.files.usecase.port.ExistingSpreadsheetRecordsPort
import com.nsp.dashboard.files.usecase.port.SectorAliasesPort
import com.nsp.dashboard.files.usecase.query.*
import com.nsp.dashboard.identity.usecase.authorization.AuthenticatedUser
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.notifications.domain.NotificationKind
import com.nsp.dashboard.notifications.domain.NotificationTotal
import com.nsp.dashboard.notifications.usecase.command.*
import com.nsp.dashboard.organization.domain.PeriodStatus
import com.nsp.dashboard.organization.usecase.port.*
import com.nsp.dashboard.shared.domain.AccessDeniedException
import com.nsp.dashboard.shared.domain.ValidationException
import io.mockk.*
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.UUID
import kotlin.test.*

class NotificationListUseCaseTest {
    private val organization = mockk<OrganizationLookupPort>()
    private val aliases = mockk<SectorAliasesPort> { every { aliases() } returns mapOf("ENFERMARIA 5 A" to "5A BETA") }
    private val existing = mockk<ExistingSpreadsheetRecordsPort> {
        every { notificationTotals(any()) } returns emptyMap(); every { breakdownRows(any(), any()) } returns 0
    }
    private val alfa = SectorReference(UUID.randomUUID(), "5A - ALFA", true)
    private val beta = SectorReference(UUID.randomUUID(), "5A BETA", true)
    private val norte = SectorReference(UUID.randomUUID(), "ALA NORTE", true)
    private val semDano = ClassificationReference(UUID.randomUUID(), "INCIDENTE SEM DANO", true)
    private val enfermeiro = ProfessionalCategoryReference(UUID.randomUUID(), "ENFERMEIRO", true)
    private val outras = ProfessionalCategoryReference(UUID.randomUUID(), "OUTRAS CATEGORIAS PROFISSIONAIS", true)
    private fun periods(vararg sectors: SectorReference) = sectors.flatMap { s -> (1..2).map { PeriodReference(UUID.nameUUIDFromBytes("${s.id}$it".toByteArray()), s, it, 2031, PeriodStatus.OPEN, true) } }
    private fun query(): PreviewNotificationListQuery {
        every { organization.listSectors() } returns listOf(alfa, beta, norte)
        every { organization.listPeriods(listOf(2031)) } returns periods(alfa, beta, norte)
        every { organization.listClassifications() } returns listOf(semDano)
        every { organization.listProfessionalCategories() } returns listOf(enfermeiro, outras)
        return PreviewNotificationListQuery(organization, aliases, existing)
    }
    private fun row(month: Int, notified: String?, notifier: String = "CIHDOTT", category: String = "ENFERMEIRO", description: String? = "Queda / Da própria altura") =
        NotificationListRow(month, notified, notifier, "INCIDENTE SEM DANO", category, description, 2)
    private val list = NotificationList("lista", 2031, listOf(
        row(1, "ALA NORTE", notifier = "ALA NORTE"), row(1, "ALA NORTE", category = "OUTRAS CATEGORIAS"), row(2, "5 A"), row(2, null),
    ), emptyList(), hasNotifier = true, hasDescription = true)

    @Test fun `previa pergunta o que nao reconhece e nao escolhe a unidade ambigua`() {
        val plan = query().execute(NotificationListInput(list, "NOTIFICAÇÃO 2031.xlsx"))
        val ambiguous = plan.units.single { it.source == "5 A" }
        assertNull(ambiguous.sector); assertEquals("5A BETA", ambiguous.hint?.name)
        assertTrue(plan.problems.any { "\"5 A\"" in it && "5A BETA" in it && "5A - ALFA" in it })
        assertTrue(plan.problems.any { "OUTRAS CATEGORIAS" in it && "OUTRAS CATEGORIAS PROFISSIONAIS" in it })
        assertTrue(plan.problems.any { it.startsWith("Falta dizer se as descrições entram") })
        assertTrue(plan.warnings.any { it.startsWith("1 linha sem setor notificado") })
        // Mês da lista sem linha na unidade conta zero: a lista é completa.
        assertEquals(listOf(2, 0), plan.inputs.getValue(NotificationKind.TOTAL).map { it.values["totalQuantity"] })
        assertEquals(1, plan.inputs.getValue(NotificationKind.SELF).first().values["notificationQuantity"])
        assertEquals(50.0, plan.inputs.getValue(NotificationKind.SELF).first().values["notificationPercentage"])
    }

    @Test fun `com as escolhas da ficha a previa fecha e monta os lancamentos`() {
        val choices = NotificationListChoices(units = mapOf("5 A" to beta.id.toString()), categories = mapOf("OUTRAS CATEGORIAS" to outras.id.toString()), descriptions = false)
        val plan = query().execute(NotificationListInput(list, "NOTIFICAÇÃO 2031.xlsx", choices))
        assertEquals(emptyList(), plan.problems)
        assertEquals(3, plan.toLoad)
        assertEquals(4, plan.inputs.getValue(NotificationKind.TOTAL).size)
        assertEquals(setOf(enfermeiro.id, outras.id), plan.inputs.getValue(NotificationKind.PROFESSIONAL_CATEGORY).map { it.values["professionalCategoryId"] }.toSet())
        assertNull(plan.inputs[NotificationKind.DESCRIPTION])
        val skipped = query().execute(NotificationListInput(list.copy(year = null), "x.xlsx", choices.copy(units = mapOf("5 A" to "skip", "ALA NORTE" to "skip"))))
        assertTrue(skipped.problems.any { it.startsWith("Falta o ano") }); assertTrue(skipped.problems.contains("Nenhuma unidade escolhida para carregar."))
    }

    @Test fun `gravacao recusa pendencia, exige permissao e substitui as linhas dos meses`() {
        val user = mockk<AuthenticatedUser>(relaxed = true) { every { has(any()) } returns true }
        val current = mockk<CurrentUserProvider> { every { require() } returns user }
        val batch = mockk<UpsertNotificationBatchUseCase>()
        val prune = mockk<PruneNotificationRowsUseCase> { every { execute(any(), any(), any(), any()) } returns 2 }
        val audit = mockk<RegisterAuditEntryUseCase>(relaxed = true)
        every { organization.resolvePeriodForLaunch(any()) } answers { mockk() }
        val record = NotificationTotal(UUID.randomUUID(), UUID.randomUUID(), norte.id, 1, null, Instant.EPOCH, Instant.EPOCH)
        every { batch.execute(any(), any()) } answers { NotificationBatchResult(secondArg<List<NotificationInput>>().size, secondArg<List<NotificationInput>>().size, 0, 0,
            secondArg<List<NotificationInput>>().mapIndexed { i, _ -> NotificationBatchItem(i, NotificationItemStatus.CREATED, record) }) }
        val importer = ImportNotificationListUseCase(query(), current, batch, prune, organization, audit, recorderFor(InMemoryDataImportBatches(), current))
        assertFailsWith<ValidationException> { importer.execute(NotificationListInput(list, "NOTIFICAÇÃO 2031.xlsx")) }
        verify { batch wasNot Called }
        val choices = NotificationListChoices(units = mapOf("5 A" to beta.id.toString()), categories = mapOf("OUTRAS CATEGORIAS" to "skip"), descriptions = true)
        val result = importer.execute(NotificationListInput(list, "NOTIFICAÇÃO 2031.xlsx", choices))
        assertEquals(2, result.units); assertEquals(listOf(1, 2), result.months)
        verify { prune.execute(NotificationKind.CLASSIFICATION, any(), any(), any()) }
        verify { prune.execute(NotificationKind.PROFESSIONAL_CATEGORY, any(), any(), any()) }
        verify { prune.execute(NotificationKind.DESCRIPTION, any(), any(), any()) }
        verify(exactly = 0) { prune.execute(NotificationKind.TOTAL, any(), any(), any()) }
        every { user.has("NOTIFICATION_BY_DESCRIPTION_DELETE") } returns false
        assertFailsWith<AccessDeniedException> { importer.execute(NotificationListInput(list, "NOTIFICAÇÃO 2031.xlsx", choices)) }
    }
}
