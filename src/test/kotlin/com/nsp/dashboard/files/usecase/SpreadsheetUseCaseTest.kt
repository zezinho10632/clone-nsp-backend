package com.nsp.dashboard.files.usecase

import com.nsp.dashboard.files.domain.*
import com.nsp.dashboard.files.usecase.port.*
import com.nsp.dashboard.files.usecase.query.*
import com.nsp.dashboard.files.usecase.command.*
import com.nsp.dashboard.organization.usecase.port.*
import com.nsp.dashboard.organization.domain.PeriodStatus
import com.nsp.dashboard.identity.usecase.authorization.*
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.indicators.domain.IndicatorKind
import com.nsp.dashboard.indicators.usecase.command.*
import com.nsp.dashboard.notifications.domain.NotificationKind
import com.nsp.dashboard.notifications.usecase.command.*
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.shared.domain.AccessDeniedException
import io.mockk.*
import org.junit.jupiter.api.Test
import java.util.UUID
import kotlin.test.*

class SpreadsheetUseCaseTest {
    private val organization = mockk<OrganizationLookupPort>()
    private val aliases = mockk<SectorAliasesPort> { every { aliases() } returns emptyMap() }
    private val existing = mockk<ExistingSpreadsheetRecordsPort> { every { count(any(), any()) } returns SpreadsheetBlock.entries.associateWith { 0 }; every { current(any(), any()) } returns emptyMap() }
    private val sector = SectorReference(UUID.randomUUID(), "Ala Fictícia", true)
    private val period = PeriodReference(UUID.randomUUID(), sector, 1, 2030, PeriodStatus.OPEN, true)
    private fun query(): PreviewSpreadsheetImportQuery {
        every { organization.listSectors() } returns listOf(sector)
        every { organization.listPeriods(listOf(2030)) } returns listOf(period)
        every { organization.listClassifications() } returns emptyList()
        every { organization.listProfessionalCategories() } returns emptyList()
        return PreviewSpreadsheetImportQuery(organization, aliases, existing)
    }
    @Test fun `previa soma os tres indicadores uma vez por setor resolvido com periodo`() {
        val query = query()
        val counts = mapOf(SpreadsheetBlock.COMPLIANCE to 1, SpreadsheetBlock.FALL_RISK to 1,
            SpreadsheetBlock.PRESSURE_INJURY to 1, SpreadsheetBlock.NOTIFICATIONS to 8, SpreadsheetBlock.ADVERSE_EVENTS to 1)
        every { existing.count(sector.id, period.id) } returns counts
        val plan = query.execute(SpreadsheetImportInput(1, 2030, ParsedSpreadsheet(listOf(
            SpreadsheetRow(SpreadsheetBlock.COMPLIANCE, sector.name, emptyMap()),
            SpreadsheetRow(SpreadsheetBlock.FALL_RISK, sector.name.uppercase(), emptyMap()),
            SpreadsheetRow(SpreadsheetBlock.COMPLIANCE, "Ala Desconhecida", emptyMap())))))
        // Carga modular: só contam os blocos que entram (aqui COMPLIANCE e FALL_RISK); o de LP não seria sobrescrito.
        assertEquals(2, plan.summary.existingRecords)
        assertEquals(counts.filterKeys { it in plan.selected }, plan.sectors.single { it.sectorId == sector.id }.existing)
        assertEquals(listOf(SpreadsheetBlock.COMPLIANCE, SpreadsheetBlock.FALL_RISK), plan.selected)
        assertTrue(plan.sectors.single { it.sectorId == null }.existing.values.all { it == 0 })
        verify(exactly = 1) { existing.count(sector.id, period.id) }
        every { organization.listPeriods(listOf(2030)) } returns emptyList()
        clearMocks(existing, answers = false)
        assertEquals(0, query.execute(SpreadsheetImportInput(1, 2030,
            ParsedSpreadsheet(listOf(SpreadsheetRow(SpreadsheetBlock.COMPLIANCE, sector.name, emptyMap()))))).summary.existingRecords)
        verify { existing wasNot Called }
    }
    @Test fun `preview sinaliza grafias desconhecidas campos e periodo ausente sem inventar valores`() {
        val query = query()
        every { organization.listPeriods(listOf(2030)) } returns emptyList()
        val input = SpreadsheetImportInput(1, 2030, ParsedSpreadsheet(listOf(
            SpreadsheetRow(SpreadsheetBlock.COMPLIANCE, "Ala Fictícia", mapOf("completeWristband" to 90.0)),
            SpreadsheetRow(SpreadsheetBlock.FALL_RISK, "Ala Inexistente", emptyMap()))))
        val plan = query.execute(input)
        assertEquals(listOf("Ala Inexistente"), plan.unrecognized)
        assertTrue(plan.pending.any { it.field == "period" })
        assertTrue(plan.pending.any { it.field == "fallRiskAssessmentAdmission" })
        assertEquals(90.0, plan.summary.goalAverage)
        assertTrue(plan.indicators.isEmpty()); assertTrue(plan.notifications.isEmpty())
        assertTrue(plan.sectors.zipWithNext().all { (a,b) -> a.density >= b.density })
    }
    @Test fun `notificacoes agrupam por setor notificado e auto pelo notificador`() {
        val query = query()
        val other = SectorReference(UUID.randomUUID(), "Ala Vizinha", true)
        every { organization.listSectors() } returns listOf(sector, other)
        every { organization.listClassifications() } returns listOf(ClassificationReference(UUID.randomUUID(), "Classe Fictícia", true))
        every { organization.listProfessionalCategories() } returns listOf(ProfessionalCategoryReference(UUID.randomUUID(), "Categoria Fictícia", true))
        val rows = listOf(sector.name, other.name).map { SpreadsheetRow(SpreadsheetBlock.NOTIFICATIONS, it, emptyMap(), sector.name, "Categoria Fictícia", "Classe Fictícia", "Descrição Fictícia") }
        val plan = query.execute(SpreadsheetImportInput(1,2030,ParsedSpreadsheet(rows)))
        assertEquals(2, plan.notifications.getValue(NotificationKind.TOTAL).single().values["totalQuantity"])
        assertEquals(1, plan.notifications.getValue(NotificationKind.SELF).single().values["notificationQuantity"])
        assertEquals(50.0, plan.notifications.getValue(NotificationKind.SELF).single().values["notificationPercentage"])
        assertEquals(1, plan.notifications.getValue(NotificationKind.DESCRIPTION).size)
        assertEquals(2, plan.notifications.getValue(NotificationKind.DESCRIPTION).single().values["descriptionQuantity"])
    }
    @Test fun `linhas duplicadas nao escolhem um valor arbitrario e campos incompletos nao sobrescrevem`() {
        val query = query()
        val row = SpreadsheetRow(SpreadsheetBlock.COMPLIANCE, sector.name, SpreadsheetPolicy.complianceFields.associateWith { 90.0 })
        val plan = query.execute(SpreadsheetImportInput(1,2030,ParsedSpreadsheet(listOf(row,row))))
        assertTrue(plan.indicators.isEmpty()); assertTrue(plan.pending.any { it.field == "rows" })
    }
    @Test fun `preview avisa sobre competencia fechada antes de confirmar`() {
        val preview=query()
        every { organization.listPeriods(listOf(2030)) } returns listOf(period.copy(status=PeriodStatus.CLOSED))
        val input=SpreadsheetImportInput(1,2030,ParsedSpreadsheet(listOf(SpreadsheetRow(SpreadsheetBlock.COMPLIANCE,sector.name,
            SpreadsheetPolicy.complianceFields.associateWith { 90.0 }))))
        assertTrue(preview.execute(input).pending.any { it.field=="period" && it.message=="Período fechado não aceita lançamento" })
    }
    @Test fun `todas as 53 grafias do contrato resolvem contra catalogo independente com UUIDs ficticios`() {
        val mapper=tools.jackson.module.kotlin.jacksonObjectMapper()
        val raw=javaClass.getResourceAsStream("/files/sector-aliases.json")!!.use(mapper::readTree)
        val mapping=raw.properties().associate { it.key to it.value.asString() }
        assertEquals(53,mapping.size)
        assertEquals("2A ONCOHEMATO",mapping["ENFERMARIA 2 A"])
        assertEquals("2B - CARDIO",mapping["2B CARDIO"])
        assertEquals("UTI ONCOHEMATO",mapping["UTI ONCOHEMATOLOGIA"])
        val known=listOf("1A","1B","1C","2A - GASTRO","2A ONCOHEMATO","2B - CARDIO","2B NEUROCLINICA","2C","3A","3B","4A ONCOHEMATO","4B","4C",
            "CENTRO OBSTÉTRICO","EMERGÊNCIA ADULTO","EMERGÊNCIA PEDIÁTRICA","INTERMEDIÁRIO B","INTERMEDIÁRIO C",
            "UTI CARDIOVASCULAR","UTI GERAL 1","UTI GERAL 2","UTI NEUROLÓGICA","UTI ONCOHEMATO").map { SectorReference(UUID.randomUUID(),it,true) }
        every { aliases.aliases() } returns mapping
        every { organization.listSectors() } returns known
        every { organization.listPeriods(listOf(2030)) } returns known.map { PeriodReference(UUID.randomUUID(),it,1,2030,PeriodStatus.OPEN,true) }
        every { organization.listClassifications() } returns emptyList()
        every { organization.listProfessionalCategories() } returns emptyList()
        val plan=PreviewSpreadsheetImportQuery(organization,aliases,existing).execute(SpreadsheetImportInput(1,2030,
            ParsedSpreadsheet(mapping.keys.map { SpreadsheetRow(SpreadsheetBlock.NOTIFICATIONS,it,emptyMap(),it) })))
        assertTrue(plan.unrecognized.isEmpty()); assertTrue(plan.sectors.all { it.sectorId!=null })
        assertEquals(53,plan.sectors.sumOf { it.spellings.size }); assertEquals(53,plan.summary.notificationRows)
        assertEquals(53,plan.notifications.getValue(NotificationKind.TOTAL).sumOf { it.values["totalQuantity"] as Int })
    }
    @Test fun `permissao create faltante precede toda consulta e gravacao`() {
        val preview = mockk<PreviewSpreadsheetImportQuery>()
        val user = mockk<CurrentUserProvider> { every { require() } returns AuthenticatedUser(UUID.randomUUID(),"x@exemplo.test","Fictício",Role.MANAGER,emptySet()) }
        val indicators = mockk<UpsertIndicatorBatchUseCase>(); val notifications = mockk<UpsertNotificationBatchUseCase>(); val audit = mockk<RegisterAuditEntryUseCase>()
        val usecase = ImportSpreadsheetUseCase(preview,user,indicators,notifications,audit,organization,recorderFor(InMemoryDataImportBatches(),user))
        assertFailsWith<AccessDeniedException> { usecase.execute(SpreadsheetImportInput(1,2030,ParsedSpreadsheet(listOf(SpreadsheetRow(SpreadsheetBlock.COMPLIANCE,sector.name,emptyMap()))))) }
        verify { preview wasNot Called; indicators wasNot Called; notifications wasNot Called; organization wasNot Called; audit wasNot Called }
    }
    @Test fun `falha de lote propaga sem concluir auditoria da importacao`() {
        val preview = mockk<PreviewSpreadsheetImportQuery>()
        val user = mockk<CurrentUserProvider> { every { require() } returns AuthenticatedUser(UUID.randomUUID(),"x@exemplo.test","Fictício",Role.ADMIN,setOf("COMPLIANCE_INDICATOR_CREATE")) }
        val indicators = mockk<UpsertIndicatorBatchUseCase>(); val notifications = mockk<UpsertNotificationBatchUseCase>(); val audit = mockk<RegisterAuditEntryUseCase>()
        val input = SpreadsheetImportInput(1,2030,ParsedSpreadsheet(listOf(SpreadsheetRow(SpreadsheetBlock.COMPLIANCE,sector.name,emptyMap()))))
        val plan = query().execute(input).copy(indicators = mapOf(IndicatorKind.COMPLIANCE to listOf(IndicatorInput(period.id,sector.id,emptyMap()))))
        every { preview.execute(input) } returns plan
        every { organization.resolvePeriodForLaunch(period.id) } returns period
        every { indicators.execute(any(),any()) } throws IllegalStateException("Falha fictícia")
        assertFailsWith<IllegalStateException> { ImportSpreadsheetUseCase(preview,user,indicators,notifications,audit,organization,recorderFor(InMemoryDataImportBatches(),user)).execute(input) }
        verify { notifications wasNot Called; audit wasNot Called }
    }
    @Test fun `importacao soma criacoes sobrescritas e pendencias depois de travar competencias`() {
        val preview=mockk<PreviewSpreadsheetImportQuery>()
        val user=mockk<CurrentUserProvider> { every { require() } returns AuthenticatedUser(UUID.randomUUID(),"x@exemplo.test","Fictício",Role.ADMIN,
            setOf("COMPLIANCE_INDICATOR_CREATE","NOTIFICATION_TOTAL_CREATE","SELF_NOTIFICATION_CREATE")) }
        val indicators=mockk<UpsertIndicatorBatchUseCase>(); val notifications=mockk<UpsertNotificationBatchUseCase>()
        val audit=mockk<RegisterAuditEntryUseCase>(relaxed=true)
        val input=SpreadsheetImportInput(1,2030,ParsedSpreadsheet(listOf(
            SpreadsheetRow(SpreadsheetBlock.COMPLIANCE,sector.name,SpreadsheetPolicy.complianceFields.associateWith { 90.0 }),
            SpreadsheetRow(SpreadsheetBlock.NOTIFICATIONS,sector.name,emptyMap(),sector.name))))
        val plan=query().execute(input)
        every { preview.execute(input) } returns plan
        every { organization.resolvePeriodForLaunch(period.id) } returns period
        every { indicators.execute(IndicatorKind.COMPLIANCE,any()) } returns IndicatorBatchResult(1,0,1,0,emptyList())
        every { notifications.execute(NotificationKind.TOTAL,any()) } returns NotificationBatchResult(1,1,0,0,emptyList())
        every { notifications.execute(NotificationKind.SELF,any()) } returns NotificationBatchResult(1,0,1,0,emptyList())
        val result=ImportSpreadsheetUseCase(preview,user,indicators,notifications,audit,organization,recorderFor(InMemoryDataImportBatches(),user)).execute(input)
        assertEquals(1,result.blocks.sumOf { it.created }); assertEquals(2,result.blocks.sumOf { it.updated })
        assertEquals(plan.pending.size,result.blocks.sumOf { it.pending }); assertEquals(plan.pending,result.pending)
        verifyOrder { organization.resolvePeriodForLaunch(period.id); indicators.execute(any(),any()); notifications.execute(any(),any()); audit.execute(any()) }
        verify(exactly=1) { audit.execute(match { it.resource=="SpreadsheetImport" && it.periodMonth==1 && it.periodYear==2030 && it.details.contains("1 criações, 2 sobrescritas") }) }
    }
    private val full = SpreadsheetPolicy.complianceFields.associateWith { 90.0 }
    private fun allBlocks() = ParsedSpreadsheet(listOf(
        SpreadsheetRow(SpreadsheetBlock.NOTIFICATIONS, sector.name, emptyMap(), sector.name, description = "Descrição fictícia"),
        SpreadsheetRow(SpreadsheetBlock.COMPLIANCE, sector.name, full),
        SpreadsheetRow(SpreadsheetBlock.FALL_RISK, sector.name, mapOf("lowRisk" to 50.0, "mediumRisk" to 40.0, "highRisk" to 19.0)),
        SpreadsheetRow(SpreadsheetBlock.PRESSURE_INJURY, sector.name, mapOf("notAssessed" to 10.0)),
        SpreadsheetRow(SpreadsheetBlock.ADVERSE_EVENTS, sector.name, mapOf("quantityCases" to 2.0, "quantityNotifications" to 3.0))))
    @Test fun `previa com blocos escolhidos usa so as linhas deles para tudo`() {
        val query = query()
        every { existing.count(sector.id, period.id) } returns SpreadsheetBlock.entries.associateWith { 1 }
        every { existing.current(sector.id, period.id) } returns SpreadsheetBlock.entries.associateWith { mapOf("x" to 1.0) }
        val plan = query.execute(SpreadsheetImportInput(1, 2030, allBlocks(), blocks = setOf(SpreadsheetBlock.ADVERSE_EVENTS)))
        assertEquals(SpreadsheetBlock.entries, plan.available); assertEquals(listOf(SpreadsheetBlock.ADVERSE_EVENTS), plan.selected)
        val unit = plan.sectors.single()
        assertEquals(setOf(SpreadsheetBlock.ADVERSE_EVENTS), unit.blocks.keys); assertEquals(setOf(SpreadsheetBlock.ADVERSE_EVENTS), unit.existing.keys)
        assertEquals(setOf(SpreadsheetBlock.ADVERSE_EVENTS), unit.current.keys); assertTrue(unit.missing.isEmpty())
        // Sem pendência "Dado ausente" de notificações ou LP, sem aviso de risco, nada de indicador a gravar.
        assertTrue(plan.pending.isEmpty(), plan.pending.toString()); assertTrue(plan.warnings.isEmpty(), plan.warnings.toString())
        assertTrue(plan.indicators.isEmpty()); assertEquals(setOf(NotificationKind.ADVERSE), plan.notifications.keys)
        assertEquals(0, plan.summary.existingRecords); assertEquals(0, plan.summary.notificationRows); assertEquals(2, plan.summary.adverseCases)
        assertNull(plan.summary.goalAverage)
        // Sem escolha: todos os blocos, como antes (inclui o aviso de risco e a pendência do LP incompleto).
        val all = query.execute(SpreadsheetImportInput(1, 2030, allBlocks()))
        assertEquals(SpreadsheetBlock.entries, all.selected); assertEquals(3, all.summary.existingRecords)
        assertTrue(all.warnings.any { it.code == "RISK_SUM" }); assertTrue(all.pending.any { it.block == SpreadsheetBlock.PRESSURE_INJURY })
    }
    @Test fun `escolha sem nenhum bloco com dado e recusada no campo blocks`() {
        val ex = assertFailsWith<SpreadsheetValidationException> { query().execute(SpreadsheetImportInput(1, 2030,
            ParsedSpreadsheet(listOf(SpreadsheetRow(SpreadsheetBlock.NOTIFICATIONS, sector.name, emptyMap(), sector.name))), blocks = setOf(SpreadsheetBlock.COMPLIANCE))) }
        assertTrue(ex.details.toString().contains("field=blocks"))
    }
    @Test fun `gravacao exige so as permissoes dos blocos escolhidos e grava so eles`() {
        val preview = query()
        val user = mockk<CurrentUserProvider> { every { require() } returns AuthenticatedUser(UUID.randomUUID(),"x@exemplo.test","Fictício",Role.MANAGER,setOf("ADVERSE_EVENT_CREATE")) }
        val indicators = mockk<UpsertIndicatorBatchUseCase>(); val notifications = mockk<UpsertNotificationBatchUseCase>()
        val audit = mockk<RegisterAuditEntryUseCase>(relaxed = true)
        every { organization.resolvePeriodForLaunch(period.id) } returns period
        every { notifications.execute(NotificationKind.ADVERSE, any()) } returns NotificationBatchResult(1,1,0,0,emptyList())
        val usecase = ImportSpreadsheetUseCase(preview,user,indicators,notifications,audit,organization,recorderFor(InMemoryDataImportBatches(),user))
        // Sem escolha o arquivo inteiro exige as permissões de todos os blocos.
        assertFailsWith<AccessDeniedException> { usecase.execute(SpreadsheetImportInput(1, 2030, allBlocks())) }
        val result = usecase.execute(SpreadsheetImportInput(1, 2030, allBlocks(), blocks = setOf(SpreadsheetBlock.ADVERSE_EVENTS)))
        assertEquals(listOf(SpreadsheetBlock.ADVERSE_EVENTS), result.selected); assertEquals(SpreadsheetBlock.entries, result.available)
        assertEquals(SpreadsheetBlock.entries, result.blocks.map { it.block })
        assertEquals(1, result.blocks.single { it.block == SpreadsheetBlock.ADVERSE_EVENTS }.created)
        assertTrue(result.blocks.filter { it.block != SpreadsheetBlock.ADVERSE_EVENTS }.all { it.created == 0 && it.updated == 0 && it.pending == 0 })
        verify(exactly = 1) { notifications.execute(NotificationKind.ADVERSE, any()) }
        verify { indicators wasNot Called }
        confirmVerified(notifications)
    }
    @Test fun `conferencia avisa antes de gravar, riscos que nao somam 100, notificacoes sem descricao e mes diferente`() {
        val query = query()
        val clean = SpreadsheetImportInput(1, 2030, ParsedSpreadsheet(listOf(
            SpreadsheetRow(SpreadsheetBlock.FALL_RISK, sector.name, mapOf("lowRisk" to 40.0, "mediumRisk" to 40.0, "highRisk" to 20.0)),
            SpreadsheetRow(SpreadsheetBlock.PRESSURE_INJURY, sector.name, mapOf("notAssessed" to 10.0, "lowRisk" to 20.0, "moderateRisk" to 20.0, "mediumRisk" to 20.0, "highRisk" to 20.0, "veryHigh" to 10.0)),
            SpreadsheetRow(SpreadsheetBlock.NOTIFICATIONS, sector.name, emptyMap(), sector.name, description = "Descrição fictícia"))))
        assertTrue(query.execute(clean).warnings.isEmpty())
        val bad = SpreadsheetImportInput(1, 2030, ParsedSpreadsheet(listOf(
            SpreadsheetRow(SpreadsheetBlock.FALL_RISK, sector.name, mapOf("lowRisk" to 50.0, "mediumRisk" to 40.0, "highRisk" to 19.0)),            // 109%
            SpreadsheetRow(SpreadsheetBlock.PRESSURE_INJURY, sector.name, mapOf("notAssessed" to 10.0, "lowRisk" to 20.0, "moderateRisk" to 20.0, "mediumRisk" to 20.0, "highRisk" to 21.0, "veryHigh" to 10.0)), // 101% dentro da folga de 1
            SpreadsheetRow(SpreadsheetBlock.NOTIFICATIONS, sector.name, emptyMap(), sector.name, description = "Descrição fictícia"),
            SpreadsheetRow(SpreadsheetBlock.NOTIFICATIONS, sector.name, emptyMap(), sector.name)), sheetMonth = 8, sheetYear = 2030))
        val warnings = query.execute(bad).warnings
        assertEquals(setOf("RISK_SUM", "NOTIFICATIONS_VS_DESCRIPTIONS", "MONTH_MISMATCH"), warnings.map { it.code }.toSet())
        assertEquals(1, warnings.count { it.code == "RISK_SUM" }); assertTrue(warnings.first { it.code == "RISK_SUM" }.message.contains("109%"))
        assertTrue(warnings.first { it.code == "NOTIFICATIONS_VS_DESCRIPTIONS" }.message.contains("2 notificações, mas só 1"))
        assertTrue(warnings.first { it.code == "MONTH_MISMATCH" }.message.contains("agosto de 2030") && warnings.first { it.code == "MONTH_MISMATCH" }.message.contains("janeiro de 2030"))
    }
}
