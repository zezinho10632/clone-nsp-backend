package com.nsp.dashboard.monitoring.usecase

import com.nsp.dashboard.monitoring.MonitoringFixtures as F
import com.nsp.dashboard.monitoring.domain.*
import com.nsp.dashboard.monitoring.usecase.command.*
import com.nsp.dashboard.monitoring.usecase.authorization.MonitoringAccessPolicy
import com.nsp.dashboard.monitoring.usecase.port.MonitoringRepositoryPort
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.authorization.*
import com.nsp.dashboard.organization.domain.PeriodStatus
import com.nsp.dashboard.organization.usecase.port.*
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.shared.domain.*
import io.mockk.*
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.*

class MonitoringEntryUseCaseTest {
    private val repository = mockk<MonitoringRepositoryPort>()
    private val current = mockk<CurrentUserProvider>()
    private val organization = mockk<OrganizationLookupPort>()
    private val publish = mockk<PublishMonitoringIndicatorsUseCase>(relaxed = true)
    private val audit = mockk<RegisterAuditEntryUseCase>(relaxed = true)
    private val fields = F.fields()
    private val clock = Clock.fixed(F.at, ZoneOffset.UTC)
    private val period = PeriodReference(UUID.randomUUID(), SectorReference(F.sectorId, "Unidade Fictícia", true), 10, 2026, PeriodStatus.OPEN, true)
    private var unit = MonitoringDistribution(period.id, "2026-10", F.sectorId, F.user)
    private val entries = mutableMapOf<UUID, MonitoringEntry>()
    private val fixes = mutableListOf<MonitoringFix>()
    private var actor = AuthenticatedUser(F.user.id, F.user.email, F.user.name, Role.COLLABORATOR, setOf("MONITORING_ENTRY_CREATE", "MONITORING_ENTRY_UPDATE", "MONITORING_ENTRY_DELETE", "MONITORING_SEND"))
    private val access = MonitoringAccessPolicy(current, repository, organization)
    private val save = SaveMonitoringEntryUseCase(repository, access, audit, clock)
    private val delete = DeleteMonitoringEntryUseCase(repository, access, audit, clock)
    init {
        every { current.require() } answers { actor }
        every { organization.listPeriods(F.sectorId, 2026) } returns listOf(period)
        every { organization.resolvePeriodForLaunch(period.id) } returns period
        every { repository.distributions("2026-10") } answers { listOf(unit) }
        every { repository.distribution(period.id) } answers { unit }
        every { repository.fields(any()) } returns fields
        every { repository.sectorRules() } returns MonitoringSectorRules.none
        every { repository.choices(any()) } returns emptyMap()
        every { repository.fixes(any()) } answers { fixes.toList() }
        every { repository.entry(any()) } answers { entries[firstArg()] }
        every { repository.lockEntry(any()) } just Runs
        every { repository.saveEntry(any()) } answers { val e = firstArg<MonitoringEntry>(); entries[e.id] = e }
        every { repository.appendFix(any(), any()) } answers { fixes.add(firstArg()); Unit }
        every { repository.entries(any()) } answers { entries.values.filterNot { it.deleted } }
        every { repository.saveDistribution(any()) } answers { unit = firstArg() }
    }
    private fun manager() { actor = actor.copy(id = UUID.randomUUID(), name = "Gestor Fictício", role = Role.MANAGER, permissions = actor.permissions - "MONITORING_SEND") }
    private fun sent() { unit = unit.copy(sent = MonitoringSent(F.at, F.user.id, F.user.name, 0, 95)) }
    private fun approved() { sent(); unit = unit.copy(approved = MonitoringApproval(F.at, UUID.randomUUID(), "Administração Fictícia")) }
    private fun save(id: UUID = UUID.randomUUID(), data: MonitoringEntryData = F.patient(), reason: String? = null) = save.execute(SaveMonitoringEntryInput(id, data, reason))
    @Test fun `LGPD PUT de tablet grava iniciais e historico sem abreviar autoria`() {
        val first = save(data = F.patient().copy(name = "Ágata de Çedro Élios"))
        assertEquals("ACE", first.data.name)
        assertEquals(F.user.name, first.createdBy.name)
        assertEquals(first, save(first.id, first.data.copy(name = "Ágata de Çedro Élios")))
        save(first.id, first.data.copy(name = "Dália e Bruma"))
        assertEquals("DB", entries.getValue(first.id).data.name)
        assertEquals("DB", fixes.single().patient)
        assertEquals("ACE", fixes.single().before); assertEquals("DB", fixes.single().after)
        assertEquals(F.user.name, fixes.single().userName)
    }
    @Test fun `LGPD reeditando JSS preserva iniciais e MARIA vira M`() {
        val first = save(data = F.patient().copy(name = "JOAO DA SILVA SANTOS"))
        assertEquals("JSS", first.data.name)
        assertEquals(first, save(first.id, first.data))
        val edited = save(first.id, first.data.copy(bed = "FIC-NOVO"))
        assertEquals("JSS", edited.data.name)
        assertEquals(listOf("bed"), fixes.map { it.field })
        assertEquals("M", save(data = F.patient().copy(name = "MARIA")).data.name)
        assertEquals("JSS", save(data = F.patient().copy(name = "J.S.S")).data.name)
    }
    @Test fun `paciente salvo em branco conta no envio e no painel mas excluido nao conta`() {
        val first = save(data = F.patient().copy(notApplicable = mapOf("06" to true)))
        val send = SendMonitoringUnitUseCase(repository, access, clock)
        val sent = send.execute("2026-10", F.sectorId)
        assertEquals(4, sent.progress.done)
        for (meta in MonitoringMetas.patient) assertEquals(if (meta == "06") 0 else 1, sent.progress.metas.getValue(meta).done)
        val snapshot = com.nsp.dashboard.monitoring.usecase.query.ReadMonitoringSnapshotQuery(repository, access).execute("2026-10", F.sectorId)
        val panel = com.nsp.dashboard.monitoring.usecase.query.monitoringPanel(snapshot)
        assertEquals("notApplicable", panel.records.single().metas["06"])
        for (meta in MonitoringMetas.patient.filter { it != "06" }) assertEquals("complete", panel.records.single().metas[meta])
        delete.execute(first.id, "Registro fictício excluído")
        assertEquals(0, send.execute("2026-10", F.sectorId).progress.done)
    }
    @Test fun `CA6 mesmo PUT nao duplica nao audita nem altera horario`() {
        val first = save(); val second = save(first.id)
        assertEquals(first, second); assertEquals(1, entries.size); assertTrue(fixes.isEmpty())
        verify(exactly = 1) { repository.saveEntry(any()); audit.execute(any()) }
    }
    private fun saveBased(id: UUID, data: MonitoringEntryData, base: java.time.Instant?) = save.execute(SaveMonitoringEntryInput(id, data, null, base))
    @Test fun `base igual grava`() {
        val first = save()
        val edited = saveBased(first.id, first.data.copy(bed = "FIC-B"), first.updatedAt)
        assertEquals("FIC-B", edited.data.bed); assertEquals(1, fixes.size)
    }
    @Test fun `base diferente da 409 RECORD_CHANGED sem mudar nada`() {
        val first = save()
        val error = assertFailsWith<ConflictException> { saveBased(first.id, first.data.copy(bed = "FIC-C"), first.updatedAt.minusSeconds(60)) }
        assertEquals("RECORD_CHANGED", error.code)
        assertEquals(first, entries.getValue(first.id)); assertTrue(fixes.isEmpty())
        verify(exactly = 1) { repository.saveEntry(any()); audit.execute(any()) }
    }
    @Test fun `repetir envio ja aplicado com base antiga nao da erro`() {
        val first = save()
        val old = first.updatedAt.minusSeconds(60)
        assertEquals(first, saveBased(first.id, first.data, old))
        verify(exactly = 1) { repository.saveEntry(any()) }
    }
    @Test fun `sem base funciona como antes`() {
        val first = save()
        assertEquals("FIC-D", save(first.id, first.data.copy(bed = "FIC-D")).data.bed)
    }
    private fun saveOffline(id: UUID, data: MonitoringEntryData, offline: Boolean, deviceAt: java.time.Instant? = null) = save.execute(SaveMonitoringEntryInput(id, data, null, null, offline, deviceAt))
    @Test fun `envio da fila marca offline com o horario do aparelho e registra na auditoria`() {
        val id = UUID.randomUUID(); val madeAt = F.at.minusSeconds(3600)
        val saved = saveOffline(id, F.patient(), true, madeAt)
        assertTrue(saved.offline); assertEquals(madeAt, saved.deviceAt)
        val details = mutableListOf<String>(); verify { audit.execute(match { details.add(it.details); true }) }
        assertTrue(details.single().contains("modo offline") && details.single().contains(madeAt.toString()))
    }
    @Test fun `envio direto e envio sem o campo nao marcam offline`() {
        val direct = save(); assertFalse(direct.offline); assertNull(direct.deviceAt)
        val details = mutableListOf<String>(); verify { audit.execute(match { details.add(it.details); true }) }
        assertFalse(details.single().contains("offline"))
    }
    @Test fun `vale o ultimo envio da correcao`() {
        val id = UUID.randomUUID()
        val first = saveOffline(id, F.patient(), true, F.at)
        val direct = saveOffline(id, first.data.copy(bed = "FIC-X"), false)
        assertFalse(direct.offline); assertNull(direct.deviceAt)
        val again = saveOffline(id, direct.data.copy(bed = "FIC-Y"), true, F.at)
        assertTrue(again.offline); assertTrue(entries.getValue(id).offline)
    }
    @Test fun `gestor cria e edita proprio antes do envio e nao envia`() {
        manager(); val first = save(); assertEquals(actor.id, first.createdBy.id)
        save(first.id, first.data.copy(bed = "FIC-A")); assertEquals(1, fixes.size); assertFalse(fixes.single().afterSend)
        assertFailsWith<AccessDeniedException> { SendMonitoringUnitUseCase(repository, access, clock).execute("2026-10", F.sectorId) }
    }
    @Test fun `enviar so marca para aprovacao e aprovar publica o Dashboard`() {
        save()
        val sent = SendMonitoringUnitUseCase(repository, access, clock).execute("2026-10", F.sectorId)
        assertEquals(sent.sent, unit.sent); assertNull(unit.approved); verify(exactly = 0) { publish.execute(any()) }
        val approve = ApproveMonitoringUnitUseCase(repository, access, publish, audit, clock)
        assertFailsWith<AccessDeniedException> { approve.execute("2026-10", F.sectorId) }
        actor = actor.copy(id = UUID.randomUUID(), name = "Administração Fictícia", role = Role.ADMIN, permissions = setOf("MONITORING_DISTRIBUTION_MANAGE"))
        every { publish.execute(any()) } returns MonitoringCalculations.calculate(entries.values.map { it.data }, fields)
        approve.execute("2026-10", F.sectorId)
        assertEquals("Administração Fictícia", unit.approved?.byName); verify(exactly = 1) { publish.execute(any()) }
    }
    @Test fun `nao aprova unidade que ainda nao foi enviada`() {
        actor = actor.copy(role = Role.ADMIN, permissions = setOf("MONITORING_DISTRIBUTION_MANAGE"))
        assertFailsWith<ValidationException> { ApproveMonitoringUnitUseCase(repository, access, publish, audit, clock).execute("2026-10", F.sectorId) }
    }
    @Test fun `gestor exige justificativa para corrigir e excluir outro autor`() {
        val first = save(); manager()
        assertFailsWith<MonitoringReasonException> { save(first.id, first.data.copy(bed = "FIC-A")) }
        assertFailsWith<MonitoringReasonException> { delete.execute(first.id, null) }
        save(first.id, first.data.copy(bed = "FIC-A"), "Conferido na ficha fictícia")
        assertEquals(actor.id, fixes.single().userId); assertEquals(F.user, entries.getValue(first.id).createdBy)
    }
    @Test fun `correcao enviada exige motivo por campo e recalcula`() {
        val first = save(); sent()
        val changed = first.data.copy(bed = "FIC-A", monitoringDate = java.time.LocalDate.of(2026, 10, 17))
        assertFailsWith<MonitoringReasonException> { save(first.id, changed) }
        save(first.id, changed, "Conferido na ficha fictícia")
        assertEquals(2, fixes.size); assertTrue(fixes.all { it.afterSend && it.reason != null && it.userEmail == F.user.email })
        verify(exactly = 0) { publish.execute(any()) }
    }
    @Test fun `correcao depois de aprovado devolve a unidade para aprovacao sem mexer no Dashboard`() {
        approved(); save()
        assertNull(unit.approved); assertNotNull(unit.sent); verify(exactly = 0) { publish.execute(any()) }
    }
    @Test fun `fechado impede salvar excluir enviar mas administrador corrige`() {
        val first = save()
        every { organization.resolvePeriodForLaunch(period.id) } returns period.copy(status = PeriodStatus.CLOSED)
        assertFailsWith<MonitoringClosedException> { save() }
        assertFailsWith<MonitoringClosedException> { delete.execute(first.id, null) }
        assertFailsWith<MonitoringClosedException> { SendMonitoringUnitUseCase(repository, access, clock).execute("2026-10", F.sectorId) }
        actor = actor.copy(role = Role.ADMIN)
        save(first.id, first.data.copy(bed = "FIC-B"))
    }
    @Test fun `excluir enviado gera linha especifica preserva dados e devolve para aprovacao`() {
        val first = save(); approved()
        val removed = delete.execute(first.id, "Conferido na ficha fictícia")
        assertTrue(removed.deleted); assertEquals(first.data, removed.data)
        assertEquals("Lançamento excluído", fixes.single().question); assertEquals("existia", fixes.single().before); assertEquals("excluído", fixes.single().after)
        delete.execute(first.id, null)
        assertEquals(1, fixes.size); verify(exactly = 0) { publish.execute(any()) }; assertNull(unit.approved)
        assertFailsWith<ConflictException> { save(first.id) }
    }
    @Test fun `fora do escopo retorna proibido e colaborador nao edita autor alheio`() {
        val first = save()
        actor = actor.copy(id = UUID.randomUUID())
        assertFailsWith<AccessDeniedException> { save() }
        unit = unit.copy(extra = setOf(actor.id))
        assertFailsWith<AccessDeniedException> { save(first.id, first.data.copy(bed = "FIC-A"), "Conferido na ficha fictícia") }
        save()
    }
    @Test fun `id de outra unidade gera conflito sem gravar`() {
        val first = save(); entries[first.id] = first.copy(periodId = UUID.randomUUID())
        assertFailsWith<ConflictException> { save(first.id) }
        verify(exactly = 1) { repository.saveEntry(any()) }
    }
    @Test fun `responsavel Meta 05 so le higiene nao abre salva exclui paciente nem envia`() {
        val patient = save()
        save(patient.id, patient.data.copy(bed = "FIC-HIST"))
        val specialist = F.user.copy(id = UUID.randomUUID(), name = "Monitor Fictício")
        unit = unit.copy(hygieneResponsible = specialist, extra = setOf(specialist.id))
        actor = actor.copy(id = specialist.id, name = specialist.name)
        assertTrue(access.visible(unit))
        assertFailsWith<AccessDeniedException> { save() }
        assertFailsWith<AccessDeniedException> { delete.execute(patient.id, null) }
        assertFailsWith<AccessDeniedException> { SendMonitoringUnitUseCase(repository, access, clock).execute("2026-10", F.sectorId) }
        val snapshot = com.nsp.dashboard.monitoring.usecase.query.ReadMonitoringSnapshotQuery(repository, access)
        val query = com.nsp.dashboard.monitoring.usecase.query.GetMonitoringEntriesQuery(snapshot, access)
        assertFailsWith<AccessDeniedException> { query.execute("2026-10", F.sectorId, "patient") }
        val hygiene = save(data = F.hygiene(emptyMap()))
        save(hygiene.id, hygiene.data.copy(adornment = "SIM"))
        val data = query.execute("2026-10", F.sectorId)
        assertEquals(listOf(hygiene.id), data.entries.map { it.id })
        assertTrue(data.fixes.all { it.entryId == hygiene.id })
        assertTrue(data.unit.hygieneOnly)
        assertEquals(setOf("05"), data.unit.progress.metas.keys)
        assertEquals(unit.quotas.getValue("05"), data.unit.progress.quota)
        actor = actor.copy(id = UUID.randomUUID())
        unit = unit.copy(hygieneResponsible = specialist.copy(id = actor.id))
        assertFailsWith<AccessDeniedException> { save(hygiene.id, hygiene.data.copy(adornment = "NÃO")) }
    }
    @Test fun `responsavel da unidade continua pacientes e envio mas nao cria higiene atribuida a outra pessoa`() {
        val old = save(data = F.hygiene(emptyMap()))
        unit = unit.copy(hygieneResponsible = F.user.copy(id = UUID.randomUUID()))
        assertFailsWith<AccessDeniedException> { save(data = F.hygiene(emptyMap())) }
        save()
        val snapshot = com.nsp.dashboard.monitoring.usecase.query.ReadMonitoringSnapshotQuery(repository, access).execute("2026-10", F.sectorId)
        assertTrue(snapshot.entries.any { it.id == old.id })
        assertFalse(snapshot.units.single().hygieneOnly)
        SendMonitoringUnitUseCase(repository, access, clock).execute("2026-10", F.sectorId)
        assertNotNull(unit.sent)
    }
    @Test fun `sem responsavel Meta 05 conserva acesso e autoria atuais`() {
        val patient = save()
        val hygiene = save(data = F.hygiene(emptyMap()))
        assertFalse(access.hygieneOnly(unit))
        save(hygiene.id, hygiene.data.copy(adornment = "SIM"))
        delete.execute(patient.id, null)
        manager()
        unit = unit.copy(hygieneResponsible = F.user.copy(id = UUID.randomUUID()))
        save(data = F.hygiene(emptyMap()))
    }

}
